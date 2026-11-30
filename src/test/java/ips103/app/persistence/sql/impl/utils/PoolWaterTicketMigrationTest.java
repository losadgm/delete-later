package ips103.app.persistence.sql.impl.utils;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import ips103.app.domain.entity.Ticket;
import ips103.app.domain.entity.TicketComment;
import ips103.app.domain.entity.TicketHistoryEntry;
import ips103.app.domain.value.TicketCommentType;
import ips103.app.domain.value.TicketStatus;
import ips103.app.domain.value.TicketType;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.SqlCommandExecutor;

/** Schema replacement is exercised exclusively on temporary legacy databases. */
class PoolWaterTicketMigrationTest {
    @TempDir Path temporary;
    private Database database;
    private SqlCommandExecutor commands;
    private long employeeId;
    private long poolId;
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 9, 10, 30);

    @BeforeEach
    void legacyDatabase() throws Exception {
        String url = "jdbc:sqlite:" + temporary.resolve("legacy-tickets.db");
        database = new Database() {
            @Override public Connection getConnection() {
                try {
                    Connection connection = DriverManager.getConnection(url);
                    try (var statement = connection.createStatement()) {
                        statement.execute("PRAGMA foreign_keys = ON");
                    }
                    return connection;
                } catch (SQLException error) {
                    throw new PersistenceException("Cannot open temporary migration database", error);
                }
            }
        };
        String schema;
        try (var input = getClass().getResourceAsStream("/schema.sql")) {
            assertNotNull(input);
            schema = new String(input.readAllBytes(), StandardCharsets.UTF_8).replace(", 'POOL_WATER'", "");
        }
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            for (String raw : schema.split(";")) {
                String sql = raw.lines().map(String::strip).filter(line -> !line.startsWith("--"))
                        .collect(Collectors.joining(" ")).strip();
                // This fixture is a new, empty temporary file.
                if (!sql.isEmpty() && !sql.toLowerCase(java.util.Locale.ROOT).startsWith("drop"))
                    statement.executeUpdate(sql);
            }
            connection.commit();
        }
        database.loadData();
        commands = new SqlCommandExecutor(database);
        employeeId = commands.execute(work -> work.forEmployees().findActive().get(0).getId());
        poolId = commands.execute(work -> work.forFacilities().findAll().stream()
                .filter(facility -> facility.getType() == ips103.app.domain.value.FacilityType.POOL)
                .findFirst().orElseThrow().getId());
        commands.execute(work -> {
            var ticket = work.forTickets().save(ticket(TicketType.INSTALLATIONS));
            work.forTickets().addReporter(ticket.getId(), employeeId);
            work.forTickets().addComment(new TicketComment(0, ticket.getId(), employeeId,
                    TicketCommentType.COMMENT, "Existing comment", NOW));
            work.forTickets().addHistoryEntry(new TicketHistoryEntry(0, ticket.getId(), employeeId,
                    "status", null, TicketStatus.OPEN.name(), NOW));
            return null;
        });
    }

    @Test
    void preservesEveryTicketColumnAndChildRecordAndIsIdempotent() throws Exception {
        Map<String, List<List<String>>> before = snapshot();
        database.upgradePoolWaterTickets();
        assertEquals(before, snapshot());
        try (var files = java.nio.file.Files.list(temporary)) {
            var backups = files.filter(path -> path.getFileName().toString().contains(".before-pool-water-")).toList();
            assertEquals(1, backups.size());
            try (var connection = DriverManager.getConnection("jdbc:sqlite:" + backups.get(0));
                    var statement = connection.createStatement()) {
                try (var rows = statement.executeQuery("select sql from sqlite_master where name = 'Tickets'")) {
                    assertTrue(rows.next());
                    assertFalse(rows.getString(1).contains("'POOL_WATER'"), "Backup retains the pre-upgrade schema");
                }
                try (var rows = statement.executeQuery("select count(*) from TicketComments")) {
                    assertTrue(rows.next());
                    assertEquals(1, rows.getInt(1));
                }
            }
        }
        assertTrue(ticketSchema().contains("'POOL_WATER'"));
        database.upgradePoolWaterTickets();
        assertEquals(before, snapshot());
        var saved = commands.execute(work -> work.forTickets().save(ticket(TicketType.POOL_WATER)));
        assertTrue(saved.getId() > 0);
        assertEquals(TicketType.POOL_WATER,
                commands.execute(work -> work.forTickets().findById(saved.getId()).orElseThrow()).getType());
        assertForeignKeysEnabledAndValid();
    }

    @Test
    void defaultStartupUpgradesLegacyStorageAndSkipsItOnTheNextStartup() throws Exception {
        var before = snapshot();
        Path configuration = java.nio.file.Files.createDirectories(temporary.resolve("startup-config"));
        String url = "jdbc:sqlite:" + temporary.resolve("legacy-tickets.db").toAbsolutePath().toString().replace('\\', '/');
        java.nio.file.Files.writeString(configuration.resolve("application.properties"),
                "datasource.driver=org.sqlite.JDBC\ndatasource.url=" + url
                + "\nemployees.pagesize=30\nusers.batchsize=30\ncourse.margin.hours=4\nprivacy.controller=Club\n",
                StandardCharsets.UTF_8);
        String classpath = configuration + java.io.File.pathSeparator
                + System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        String executable = System.getProperty("os.name").startsWith("Windows") ? "java.exe" : "java";
        Path javaExecutable = Path.of(System.getProperty("java.home"), "bin", executable);
        Path output = temporary.resolve("startup.log");
        Process process = new ProcessBuilder(javaExecutable.toString(), "-cp", classpath, StartupProbe.class.getName(), url)
                .redirectErrorStream(true).redirectOutput(output.toFile()).start();
        boolean completed = process.waitFor(20, java.util.concurrent.TimeUnit.SECONDS);
        if (!completed)
            process.destroyForcibly();
        assertTrue(completed, "Isolated startup must finish");
        assertEquals(0, process.exitValue(), () -> {
            try {
                return java.nio.file.Files.readString(output);
            } catch (java.io.IOException error) {
                return error.toString();
            }
        });
        assertEquals(before, snapshot(), "Startup must preserve existing ticket and measurement data");
        assertTrue(ticketSchema().contains("'POOL_WATER'"));
        try (var files = java.nio.file.Files.list(temporary)) {
            assertEquals(1, files.filter(path ->
                    path.getFileName().toString().contains(".before-pool-water-")).count());
        }
        assertForeignKeysEnabledAndValid();
    }

    /** Runs with an isolated configuration, before AppProperties is loaded in that JVM. */
    public static final class StartupProbe {
        public static void main(String[] arguments) {
            // Fail before opening any database if classpath configuration isolation did not work.
            if (!arguments[0].equals(ips103.app.AppProperties.get("datasource.url")))
                throw new IllegalStateException("Unexpected database configuration in startup probe");
            new ips103.app.CompositionRoot();
            new ips103.app.CompositionRoot();
        }
    }

    @Test
    void preservesIndexesTriggersAndTheAutoincrementHighWaterMark() throws Exception {
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            statement.executeUpdate("update sqlite_sequence set seq = 10000 where name = 'Tickets'");
            statement.executeUpdate("create index ExistingTicketDescription on Tickets(description)");
            statement.executeUpdate("create table TicketInsertAudit(ticketId integer)");
            statement.executeUpdate("create trigger ExistingTicketAudit after insert on Tickets "
                    + "begin insert into TicketInsertAudit values (new.id); end");
        }
        database.upgradePoolWaterTickets();
        var ticket = commands.execute(work -> work.forTickets().save(ticket(TicketType.POOL_WATER)));
        assertTrue(ticket.getId() > 10000);
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            try (var rows = statement.executeQuery("select ticketId from TicketInsertAudit")) {
                assertTrue(rows.next());
                assertEquals(ticket.getId(), rows.getLong(1));
            }
            try (var rows = statement.executeQuery("select count(*) from sqlite_master where name in "
                    + "('OneOpenTicketPerDay', 'TicketsByAssignee', 'TicketsByAuthor', 'ExistingTicketDescription')")) {
                assertTrue(rows.next());
                assertEquals(4, rows.getInt(1));
            }
        }
        // The original uniqueness constraint still rejects a same-day duplicate.
        assertThrows(PersistenceException.class,
                () -> commands.execute(work -> work.forTickets().save(ticket(TicketType.POOL_WATER))));
        assertForeignKeysEnabledAndValid();
    }

    @Test
    void rollsBackTheEntireReplacementIfReferenceValidationFails() throws Exception {
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = OFF");
            statement.executeUpdate("insert into TicketReporters(ticketId, employeeId) values (999999, " + employeeId + ")");
        }
        String originalSchema = ticketSchema();
        var before = snapshot();
        assertThrows(PersistenceException.class, database::upgradePoolWaterTickets);
        assertEquals(originalSchema, ticketSchema());
        assertEquals(before, snapshot());
        try (var connection = database.getConnection(); var statement = connection.createStatement();
                var rows = statement.executeQuery("select count(*) from sqlite_master where name = 'TicketsPoolWaterUpgrade'")) {
            assertTrue(rows.next());
            assertEquals(0, rows.getInt(1));
        }
    }

    private Ticket ticket(TicketType type) {
        return new Ticket(0, 0, poolId, type, "Existing ticket", TicketStatus.OPEN,
                employeeId, null, NOW.toLocalDate(), NOW, NOW);
    }

    private String ticketSchema() throws SQLException {
        try (var connection = database.getConnection(); var statement = connection.createStatement();
                var rows = statement.executeQuery("select sql from sqlite_master where name = 'Tickets'")) {
            assertTrue(rows.next());
            return rows.getString(1);
        }
    }

    private Map<String, List<List<String>>> snapshot() throws SQLException {
        var snapshot = new LinkedHashMap<String, List<List<String>>>();
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            for (String table : List.of("Tickets", "TicketReporters", "TicketComments", "TicketHistory",
                    "Employees", "Facilities", "PoolMeasurements")) {
                var values = new ArrayList<List<String>>();
                try (var rows = statement.executeQuery("select * from " + table + " order by 1, 2")) {
                    while (rows.next()) {
                        var row = new ArrayList<String>();
                        for (int column = 1; column <= rows.getMetaData().getColumnCount(); column++)
                            row.add(rows.getString(column));
                        values.add(row);
                    }
                }
                snapshot.put(table, values);
            }
        }
        return snapshot;
    }

    private void assertForeignKeysEnabledAndValid() throws SQLException {
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            try (var rows = statement.executeQuery("PRAGMA foreign_keys")) {
                assertTrue(rows.next());
                assertEquals(1, rows.getInt(1));
            }
            try (var rows = statement.executeQuery("PRAGMA foreign_key_check")) {
                assertFalse(rows.next());
            }
        }
    }
}
