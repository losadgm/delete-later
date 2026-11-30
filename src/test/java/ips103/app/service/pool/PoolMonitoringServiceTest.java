package ips103.app.service.pool;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Ticket;
import ips103.app.domain.value.TicketType;
import ips103.app.domain.value.TicketStatus;
import ips103.app.domain.entity.User;
import ips103.app.domain.entity.User.Role;
import ips103.app.domain.value.FacilityType;
import ips103.app.domain.value.PoolReadings;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.SqlCommandExecutor;
import ips103.app.persistence.sql.impl.utils.Database;
import ips103.app.service.auth.guard.GuardedExecutor;
import ips103.app.service.auth.session.Principal;
import ips103.app.service.exceptions.AccessDeniedException;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.pool.impl.command.RecordMeasurement;

/** Real SQLite transactions, a temporary database, and guarded employee sessions. */
class PoolMonitoringServiceTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 9, 10, 30);
    @TempDir Path temporary;
    private Database database;
    private SqlCommandExecutor commands;
    private CompositionRoot root;
    private Employee employee;
    private long poolId;

    @BeforeEach
    void setUp() throws Exception {
        String url = "jdbc:sqlite:" + temporary.resolve("pool.db");
        database = new Database() {
            @Override
            public Connection getConnection() {
                try {
                    Connection connection = DriverManager.getConnection(url);
                    try (var statement = connection.createStatement()) {
                        statement.execute("PRAGMA foreign_keys = ON");
                    }
                    return connection;
                } catch (SQLException error) {
                    throw new PersistenceException("Cannot open temporary test database", error);
                }
            }
        };
        database.createDatabase();
        database.loadData();
        commands = new SqlCommandExecutor(database);
        employee = commands.execute(work -> {
            long team = work.forWorkTeams().create("Monitoring test team");
            var staff = work.forEmployees().findActive().get(0);
            staff.setWorkTeamId(team);
            work.forEmployees().update(staff);
            for (var facility : work.forFacilities().findAll()) {
                facility.setWorkTeamId(team);
                work.forFacilities().updateTeam(facility);
            }
            return staff;
        });
        root = session(Role.OPERATOR);
        poolId = root.poolMonitoring.listPools().get(0).getId();
    }

    @Test
    void persistsExactReadingsWithSessionAuthorAndClockAcrossReopening() throws Exception {
        assertTrue(root.poolMonitoring.latestMeasurement(poolId).isEmpty());
        PoolReadings readings = readings("7.200", "4.99999999999999999999999", "100", "40", "200");
        var measurement = root.poolMonitoring.recordMeasurement(poolId, readings);
        assertTrue(measurement.id() > 0);
        assertEquals(employee.getId(), measurement.employeeId());
        assertEquals(NOW, measurement.measuredAt());
        assertEquals(poolId, measurement.poolId());
        assertEquals(measurement, session(Role.OPERATOR).poolMonitoring.latestMeasurement(poolId).orElseThrow());
        assertEquals(readings, measurement.readings());
        assertTrue(measurement.readings().concerningParameters().isEmpty());
    }

    @Test
    void retainsAllSubmissionsAndOrdersByTimeThenIdentifier() throws Exception {
        var first = root.poolMonitoring.recordMeasurement(poolId, normal());
        var second = root.poolMonitoring.recordMeasurement(poolId, readings("10", "0", "20", "80", "900"));
        assertTrue(second.id() > first.id());
        assertEquals(second, root.poolMonitoring.latestMeasurement(poolId).orElseThrow());
        // A clock moved backward must not make an older timestamp the latest.
        root.clock.set(NOW.minusHours(1), ZoneOffset.UTC);
        root.poolMonitoring.recordMeasurement(poolId, normal());
        assertEquals(second, root.poolMonitoring.latestMeasurement(poolId).orElseThrow());
        root.clock.set(NOW.plusHours(1), ZoneOffset.UTC);
        var fourth = root.poolMonitoring.recordMeasurement(poolId, normal());
        assertEquals(fourth, root.poolMonitoring.latestMeasurement(poolId).orElseThrow());
        assertEquals(4, count("PoolMeasurements"));
    }

    @Test
    void rejectsIncompleteOutOfDomainAndOverflowingSubmissionsWithoutWriting() throws Exception {
        PoolReadings[] invalid = { null, new PoolReadings(null, null, null, null, null),
            readings("14.01", "1", "100", "40", "200"),
            readings("7", "-0.1", "100", "40", "200"),
            readings("7", "1", "-1", "40", "200"),
            readings("7", "1", "100", "-1", "200"),
            readings("7", "1", "100", "40", "-1"),
            readings("7", "1E309", "100", "40", "200") };
        for (PoolReadings readings : invalid) {
            BusinessException error = assertThrows(BusinessException.class,
                    () -> root.poolMonitoring.recordMeasurement(poolId, readings));
            assertTrue(error.validation().isPresent());
        }
        assertEquals(0, count("PoolMeasurements"));
        assertEquals(0, count("Tickets"));
    }

    @Test
    void listsOnlyPoolsAndRejectsMissingOrNonpoolFacilities() throws Exception {
        assertTrue(root.poolMonitoring.listPools().stream().allMatch(pool -> pool.getType() == FacilityType.POOL));
        long other = commands.execute(work -> work.forFacilities().findAll().stream()
                .filter(facility -> facility.getType() != FacilityType.POOL).findFirst().orElseThrow().getId());
        for (long id : new long[] { other, 0, -1, Long.MAX_VALUE }) {
            assertThrows(BusinessException.class, () -> root.poolMonitoring.recordMeasurement(id, normal()));
            assertThrows(BusinessException.class, () -> root.poolMonitoring.latestMeasurement(id));
        }
        assertEquals(0, count("PoolMeasurements"));
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = { "OPERATOR", "ADMIN" })
    void listsAndMonitorsOnlyPoolsAssignedToTheEmployeesTeam(Role role) throws Exception {
        long otherTeam = commands.execute(work -> work.forWorkTeams().create("Other pool team"));
        long otherPool = addPool("other-team-pool", otherTeam);
        long unassigned = addPool("unassigned-pool", null);
        long ownPool = addPool("own-team-pool", employee.getWorkTeamId());
        var viewer = session(role);
        assertEquals(java.util.List.of(poolId, ownPool), viewer.poolMonitoring.listPools().stream()
                .map(ips103.app.domain.entity.Facility::getId).toList());
        assertTrue(viewer.poolMonitoring.latestMeasurement(ownPool).isEmpty());
        assertPoolDenied(viewer, otherPool);
        assertPoolDenied(viewer, unassigned);
        assertEquals(0, count("PoolMeasurements"));
        assertEquals(0, count("Tickets"));
        viewer.poolMonitoring.recordMeasurement(ownPool, normal());
        assertEquals(1, count("PoolMeasurements"));
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = { "OPERATOR", "ADMIN" })
    void employeesWithoutATeamCannotMonitorAssignedOrUnassignedPools(Role role) throws Exception {
        long unassigned = addPool("unassigned-pool", null);
        setEmployeeTeam(null);
        var viewer = session(role);
        assertTrue(viewer.poolMonitoring.listPools().isEmpty());
        assertPoolDenied(viewer, poolId);
        assertPoolDenied(viewer, unassigned);
        assertEquals(0, count("PoolMeasurements"));
        assertEquals(0, count("Tickets"));
    }

    @Test
    void poolAndEmployeeReassignmentRevokeAccessWithoutRequiringANewSession() throws Exception {
        var saved = root.poolMonitoring.recordMeasurement(poolId, normal());
        long otherTeam = commands.execute(work -> work.forWorkTeams().create("Replacement pool team"));
        setPoolTeam(poolId, otherTeam);
        assertTrue(root.poolMonitoring.listPools().isEmpty());
        assertPoolDenied(root, poolId);
        setPoolTeam(poolId, employee.getWorkTeamId());
        assertEquals(saved, root.poolMonitoring.latestMeasurement(poolId).orElseThrow());
        setEmployeeTeam(otherTeam);
        assertTrue(root.poolMonitoring.listPools().isEmpty());
        assertPoolDenied(root, poolId);
        assertEquals(1, count("PoolMeasurements"));
        assertEquals(0, count("Tickets"));
    }

    private void assertPoolDenied(CompositionRoot viewer, long id) {
        var read = assertThrows(AccessDeniedException.class, () -> viewer.poolMonitoring.latestMeasurement(id));
        var write = assertThrows(AccessDeniedException.class, () ->
                viewer.poolMonitoring.recordMeasurement(id, readings("10", "1", "100", "40", "200")));
        assertEquals(AccessDeniedException.Reason.ANOTHER_TEAM, read.reason());
        assertEquals(AccessDeniedException.Reason.ANOTHER_TEAM, write.reason());
    }

    private long addPool(String code, Long team) throws Exception {
        try (var connection = database.getConnection(); var statement = connection.prepareStatement(
                "insert into Facilities(code, name, type, workTeamId) values (?, ?, 'POOL', ?)")) {
            statement.setString(1, code);
            statement.setString(2, code);
            statement.setObject(3, team);
            statement.executeUpdate();
        }
        return commands.execute(work -> work.forFacilities().findAll().stream()
                .filter(facility -> code.equals(facility.getCode())).findFirst().orElseThrow().getId());
    }

    private void setEmployeeTeam(Long team) throws BusinessException {
        commands.execute(work -> {
            var staff = work.forEmployees().findById(employee.getId()).orElseThrow();
            staff.setWorkTeamId(team);
            work.forEmployees().update(staff);
            return null;
        });
    }

    private void setPoolTeam(long id, Long team) throws BusinessException {
        commands.execute(work -> {
            var pool = work.forFacilities().findById(id).orElseThrow();
            pool.setWorkTeamId(team);
            work.forFacilities().updateTeam(pool);
            return null;
        });
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = { "OPERATOR", "ADMIN" })
    void permitsEmployeeRoles(Role role) throws Exception {
        assertTrue(session(role).poolMonitoring.recordMeasurement(poolId, normal()).id() > 0);
    }

    @Test
    void deniesMembersMissingEmployeeSubjectsAndLoggedOutCallers() {
        root.session.login(Principal.fromEmployee(new User(99, 1, 0, "member", Role.MEMBER), employee.getId()));
        assertDenied();
        root.session.login(new Principal(new User(99, 1, 0, "admin", Role.ADMIN), Set.of()));
        assertDenied();
        root.session.logout();
        assertDenied();
        root.session.login(Principal.fromEmployee(new User(99, 1, 0, "operator", Role.OPERATOR), Long.MAX_VALUE));
        assertThrows(BusinessException.class, () -> root.poolMonitoring.recordMeasurement(poolId, normal()));
    }

    @Test
    void guardRejectsForgedAuthor() throws Exception {
        var guarded = new GuardedExecutor(commands, root.authorization);
        assertThrows(AccessDeniedException.class, () -> guarded.execute(
                new RecordMeasurement(employee.getId() + 1, poolId, normal(), root.clock)));
        assertEquals(0, count("PoolMeasurements"));
    }

    @Test
    void rollsBackMeasurementWhenLaterOperationFails() throws Exception {
        var saved = root.poolMonitoring.recordMeasurement(poolId, normal());
        assertThrows(BusinessException.class, () -> commands.execute(work -> {
            work.forPoolMeasurements().save(poolId, employee.getId(), NOW.plusHours(1), normal());
            throw new BusinessException("Simulated later operation failure");
        }));
        assertEquals(1, count("PoolMeasurements"));
        assertEquals(saved, root.poolMonitoring.latestMeasurement(poolId).orElseThrow());
    }

    @Test
    void persistenceFailureLeavesPreviousMeasurementIntact() throws Exception {
        var saved = root.poolMonitoring.recordMeasurement(poolId, normal());
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            statement.execute("create trigger RejectPoolMeasurement before insert on PoolMeasurements "
                    + "begin select raise(abort, 'simulated storage failure'); end");
        }
        assertThrows(PersistenceException.class, () -> root.poolMonitoring.recordMeasurement(poolId, normal()));
        assertEquals(1, count("PoolMeasurements"));
        assertEquals(saved, root.poolMonitoring.latestMeasurement(poolId).orElseThrow());
    }

    @Test
    void additiveMigrationIsIdempotentAndPreservesExistingData() throws Exception {
        var saved = root.poolMonitoring.recordMeasurement(poolId, normal());
        int peopleBefore = count("People");
        database.loadScript("/migrations/001-pool-measurements.sql");
        database.loadScript("/migrations/001-pool-measurements.sql");
        assertEquals(saved, root.poolMonitoring.latestMeasurement(poolId).orElseThrow());
        assertEquals(peopleBefore, count("People"));
    }

    @Test
    void createsOneTicketAndOneCompleteReportForAllConcerningParameters() throws Exception {
        var measurement = root.poolMonitoring.recordMeasurement(poolId, readings("5.99", "0", "39", "75", "900"));
        var ticket = root.tickets.listMyTickets(employee.getId()).get(0);
        assertEquals(TicketType.POOL_WATER, ticket.getType());
        assertEquals(poolId, ticket.getFacilityId());
        assertEquals(employee.getId(), ticket.getAuthorId());
        assertEquals(TicketStatus.ASSIGNED, ticket.getStatus());
        assertEquals(NOW, ticket.getCreatedAt());
        assertEquals(1, count("Tickets"));
        var comments = commands.execute(work -> work.forTickets().findComments(ticket.getId()));
        assertEquals(1, comments.size());
        String report = comments.get(0).getText();
        assertTrue(report.contains("measurement #" + measurement.id()));
        assertTrue(report.contains("Pool: Swimming pool (#" + poolId + ")"));
        assertTrue(report.contains("Employee: " + employee.getName() + " " + employee.getSurname()));
        assertTrue(report.contains("Measured at: " + NOW));
        assertTrue(report.contains("pH: 5.99; acceptable: >= 6.0 and <= 9.0"));
        assertTrue(report.contains("Free chlorine: 0 ppm; acceptable: > 0 and < 5.0 ppm"));
        assertTrue(report.contains("Alkalinity: 39 ppm; acceptable: >= 40 and <= 200 ppm"));
        assertTrue(report.contains("Cyanuric acid: 75 ppm; acceptable: < 75 ppm"));
        assertTrue(report.contains("Calcium hardness: 900 ppm; acceptable: >= 50 and <= 899 ppm"));
        assertEquals(3, commands.execute(work -> work.forTickets().findHistory(ticket.getId()).size()).intValue());
    }

    @Test
    void acceptableReadingsCreateNoTicketsOrComments() throws Exception {
        root.poolMonitoring.recordMeasurement(poolId, normal());
        assertEquals(1, count("PoolMeasurements"));
        assertEquals(0, count("Tickets"));
        assertEquals(0, count("TicketComments"));
    }

    @Test
    void retainsRepeatedReportsFromTheSameEmployeeAndAddsOtherReportersOnlyOnce() throws Exception {
        var first = root.poolMonitoring.recordMeasurement(poolId, readings("10", "1", "100", "40", "200"));
        var ticket = root.tickets.listMyTickets(employee.getId()).get(0);
        root.clock.set(NOW.plusMinutes(1), ZoneOffset.UTC);
        var second = root.poolMonitoring.recordMeasurement(poolId, readings("11", "1", "100", "40", "200"));
        var other = commands.execute(work -> work.forEmployees().save(new Employee(0, 0, "33333333P", "Grace", "Employee",
                "grace@example.com", "Street 2", "", employee.getScheduleId(), employee.getWorkTeamId(), true, 0, 0)));
        root.session.login(Principal.fromEmployee(new User(100, 1, other.getPersonId(), "grace", Role.OPERATOR), other.getId()));
        root.clock.set(NOW.plusMinutes(2), ZoneOffset.UTC);
        var third = root.poolMonitoring.recordMeasurement(poolId, readings("12", "1", "100", "40", "200"));
        root.clock.set(NOW.plusMinutes(3), ZoneOffset.UTC);
        var fourth = root.poolMonitoring.recordMeasurement(poolId, readings("13", "1", "100", "40", "200"));
        assertEquals(1, count("Tickets"));
        assertEquals(1, count("TicketReporters"));
        var comments = commands.execute(work -> work.forTickets().findComments(ticket.getId()));
        assertEquals(4, comments.size());
        for (var measurement : new ips103.app.domain.entity.PoolMeasurement[] { first, second, third, fourth })
            assertEquals(1, comments.stream().filter(comment ->
                    comment.getText().contains("measurement #" + measurement.id() + "\n")).count());
        assertEquals(ticket.getId(), root.tickets.listMyTickets(other.getId()).get(0).getId());
        var changed = commands.execute(work -> work.forTickets().findById(ticket.getId()).orElseThrow());
        assertEquals(NOW.plusMinutes(3), changed.getUpdatedAt());
        assertEquals(ticket.getVersion() + 3, changed.getVersion());
    }

    @Test
    void assignsNewWaterTicketsAndRetainsTheExistingAuditTrailRules() throws Exception {
        commands.execute(work -> {
            long team = work.forWorkTeams().create("Pool team");
            var pool = work.forFacilities().findById(poolId).orElseThrow();
            pool.setWorkTeamId(team);
            work.forFacilities().updateTeam(pool);
            var staff = work.forEmployees().findById(employee.getId()).orElseThrow();
            staff.setWorkTeamId(team);
            work.forEmployees().update(staff);
            return null;
        });
        root.poolMonitoring.recordMeasurement(poolId, readings("10", "1", "100", "40", "200"));
        var ticket = root.tickets.listMyTickets(employee.getId()).get(0);
        assertEquals(TicketStatus.ASSIGNED, ticket.getStatus());
        assertEquals(employee.getId(), ticket.getAssigneeId());
        assertEquals(3, commands.execute(work -> work.forTickets().findHistory(ticket.getId()).size()).intValue());
    }

    @Test
    void separatesWaterTicketsFromOtherTypesAndCreatesANewTicketAfterClosingOrOnANewDay() throws Exception {
        var manual = new Ticket();
        manual.setFacilityId(poolId);
        manual.setAuthorId(employee.getId());
        manual.setType(TicketType.INSTALLATIONS);
        manual.setDescription("The pool door is broken");
        root.tickets.openTicket(manual);
        root.poolMonitoring.recordMeasurement(poolId, readings("10", "1", "100", "40", "200"));
        assertEquals(2, count("Tickets"));
        var water = commands.execute(work -> work.forTickets().findOpenDuplicate(
                poolId, TicketType.POOL_WATER, NOW.toLocalDate()).orElseThrow());
        commands.execute(work -> {
            water.setAssigneeId(employee.getId());
            water.setStatus(TicketStatus.CLOSED);
            work.forTickets().update(water);
            return null;
        });
        root.poolMonitoring.recordMeasurement(poolId, readings("11", "1", "100", "40", "200"));
        assertEquals(3, count("Tickets"));
        root.clock.set(NOW.plusDays(1), ZoneOffset.UTC);
        root.poolMonitoring.recordMeasurement(poolId, readings("12", "1", "100", "40", "200"));
        assertEquals(4, count("Tickets"));
    }

    @Test
    void acceptableFollowupDoesNotAppendAReportOrCloseTheExistingTicket() throws Exception {
        root.poolMonitoring.recordMeasurement(poolId, readings("10", "1", "100", "40", "200"));
        var ticket = root.tickets.listMyTickets(employee.getId()).get(0);
        root.poolMonitoring.recordMeasurement(poolId, normal());
        assertTrue(root.poolMonitoring.latestMeasurement(poolId).orElseThrow().readings().concerningParameters().isEmpty());
        assertEquals(1, count("Tickets"));
        assertEquals(1, count("TicketComments"));
        assertEquals(ticket, commands.execute(work -> work.forTickets().findById(ticket.getId()).orElseThrow()));
    }

    @Test
    void ticketInsertFailureRollsBackTheMeasurementAndAllTicketWrites() throws Exception {
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            statement.execute("create trigger RejectWaterTicket before insert on Tickets "
                    + "when new.type = 'POOL_WATER' begin select raise(abort, 'simulated ticket failure'); end");
        }
        assertThrows(PersistenceException.class, () ->
                root.poolMonitoring.recordMeasurement(poolId, readings("10", "1", "100", "40", "200")));
        assertEquals(0, count("PoolMeasurements"));
        assertEquals(0, count("Tickets"));
        assertEquals(0, count("TicketComments"));
        assertEquals(0, count("TicketHistory"));
    }

    @Test
    void appendedReportFailureRollsBackMeasurementAndTicketUpdate() throws Exception {
        var first = root.poolMonitoring.recordMeasurement(poolId, readings("10", "1", "100", "40", "200"));
        var ticket = root.tickets.listMyTickets(employee.getId()).get(0);
        var other = commands.execute(work -> work.forEmployees().save(new Employee(0, 0, "33333333P", "Grace", "Employee",
                "grace@example.com", "Street 2", "", employee.getScheduleId(), employee.getWorkTeamId(), true, 0, 0)));
        root.session.login(Principal.fromEmployee(new User(100, 1, other.getPersonId(), "grace", Role.OPERATOR), other.getId()));
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            statement.execute("create trigger RejectWaterReport before insert on TicketComments "
                    + "begin select raise(abort, 'simulated report failure'); end");
        }
        root.clock.set(NOW.plusMinutes(1), ZoneOffset.UTC);
        assertThrows(PersistenceException.class, () ->
                root.poolMonitoring.recordMeasurement(poolId, readings("11", "1", "100", "40", "200")));
        assertEquals(first, root.poolMonitoring.latestMeasurement(poolId).orElseThrow());
        assertEquals(ticket, commands.execute(work -> work.forTickets().findById(ticket.getId()).orElseThrow()));
        assertEquals(1, count("PoolMeasurements"));
        assertEquals(1, count("TicketComments"));
        assertEquals(0, count("TicketReporters"));
    }

    @Test
    void firstReportFailureRollsBackANewTicketItsHistoryAndTheMeasurement() throws Exception {
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            statement.execute("create trigger RejectFirstReport before insert on TicketComments "
                    + "begin select raise(abort, 'simulated report failure'); end");
        }
        assertThrows(PersistenceException.class, () ->
                root.poolMonitoring.recordMeasurement(poolId, readings("10", "1", "100", "40", "200")));
        assertEquals(0, count("PoolMeasurements"));
        assertEquals(0, count("Tickets"));
        assertEquals(0, count("TicketHistory"));
    }

    @Test
    void longExactReadingsAreRetainedWithoutExceedingTheTicketDescriptionLimit() throws Exception {
        String large = "9".repeat(300);
        root.poolMonitoring.recordMeasurement(poolId, readings("10.0000000000000000000001", large, large, large, large));
        var ticket = root.tickets.listMyTickets(employee.getId()).get(0);
        assertTrue(ticket.getDescription().length() <= Ticket.MAX_DESCRIPTION_LENGTH);
        var report = commands.execute(work -> work.forTickets().findComments(ticket.getId()).get(0).getText());
        assertTrue(report.contains("pH: 10.0000000000000000000001"));
        assertTrue(report.contains("Calcium hardness: " + large + " ppm"));
        assertTrue(report.length() > Ticket.MAX_DESCRIPTION_LENGTH);
    }

    @Test
    void additiveMigrationCreatesStorageOnADatabaseWithoutMeasurements() throws Exception {
        String legacyUrl = "jdbc:sqlite:" + temporary.resolve("legacy.db");
        Database legacy = new Database() {
            @Override
            public Connection getConnection() {
                try {
                    Connection connection = DriverManager.getConnection(legacyUrl);
                    try (var statement = connection.createStatement()) {
                        statement.execute("PRAGMA foreign_keys = ON");
                    }
                    return connection;
                } catch (SQLException error) {
                    throw new PersistenceException("Cannot open temporary legacy database", error);
                }
            }
        };
        // Minimal pre-feature database with existing parent records.
        try (var connection = legacy.getConnection(); var statement = connection.createStatement()) {
            statement.execute("create table Facilities(id integer primary key, name text)");
            statement.execute("create table Employees(id integer primary key, name text)");
            statement.execute("insert into Facilities values (1, 'Existing pool')");
            statement.execute("insert into Employees values (1, 'Existing employee')");
        }
        legacy.loadScript("/migrations/001-pool-measurements.sql");
        var legacyCommands = new SqlCommandExecutor(legacy);
        var saved = legacyCommands.execute(work -> work.forPoolMeasurements().save(1, 1, NOW, normal()));
        assertEquals(saved, legacyCommands.execute(work -> work.forPoolMeasurements().findLatest(1).orElseThrow()));
        try (var connection = legacy.getConnection(); var statement = connection.createStatement();
                var rows = statement.executeQuery("select name from Facilities where id = 1")) {
            assertTrue(rows.next());
            assertEquals("Existing pool", rows.getString(1));
        }
    }

    private void assertDenied() {
        assertThrows(AccessDeniedException.class, () -> root.poolMonitoring.listPools());
        assertThrows(AccessDeniedException.class, () -> root.poolMonitoring.latestMeasurement(poolId));
        assertThrows(AccessDeniedException.class, () -> root.poolMonitoring.recordMeasurement(poolId, normal()));
    }

    private CompositionRoot session(Role role) {
        var result = new CompositionRoot(commands);
        result.session.login(Principal.fromEmployee(
                new User(99, 1, employee.getPersonId(), "employee", role), employee.getId()));
        result.clock.set(NOW, ZoneOffset.UTC);
        return result;
    }

    private int count(String table) throws SQLException {
        try (var connection = database.getConnection(); var statement = connection.createStatement();
                var rows = statement.executeQuery("select count(*) from " + table)) {
            assertTrue(rows.next());
            return rows.getInt(1);
        }
    }

    private PoolReadings normal() {
        return readings("7.2", "1", "100", "40", "200");
    }

    private PoolReadings readings(String ph, String chlorine, String alkalinity, String acid, String hardness) {
        return new PoolReadings(new BigDecimal(ph), new BigDecimal(chlorine), new BigDecimal(alkalinity),
                new BigDecimal(acid), new BigDecimal(hardness));
    }
}
