package ips103.app.presentation.swing.pool;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Component;
import java.awt.Container;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.User;
import ips103.app.domain.entity.User.Role;
import ips103.app.domain.value.PoolParameter;
import ips103.app.domain.value.TicketStatus;
import ips103.app.domain.value.TicketType;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.SqlCommandExecutor;
import ips103.app.persistence.sql.impl.utils.Database;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.auth.session.Principal;

/** Real Swing actions through the guarded service into SQLite measurements and tickets. */
class PoolMonitoringAcceptanceTest {
    @TempDir Path temporary;
    private Database database;
    private SqlCommandExecutor commands;
    private CompositionRoot root;
    private Employee employee;
    private long poolId;
    private PoolListPanel list;
    private PoolListController listController;
    private final List<String> popups = new ArrayList<>();
    private int closed;

    @BeforeEach
    void setUp() throws Exception {
        String url = "jdbc:sqlite:" + temporary.resolve("acceptance.db");
        database = new Database() {
            @Override public Connection getConnection() {
                try {
                    Connection connection = DriverManager.getConnection(url);
                    try (var statement = connection.createStatement()) {
                        statement.execute("PRAGMA foreign_keys = ON");
                    }
                    return connection;
                } catch (SQLException error) {
                    throw new PersistenceException("Cannot open temporary acceptance database", error);
                }
            }
        };
        database.createDatabase();
        database.loadData();
        commands = new SqlCommandExecutor(database);
        employee = commands.execute(work -> {
            long team = work.forWorkTeams().create("Monitoring acceptance team");
            var staff = work.forEmployees().findActive().get(0);
            staff.setWorkTeamId(team);
            work.forEmployees().update(staff);
            for (var facility : work.forFacilities().findAll()) {
                facility.setWorkTeamId(team);
                work.forFacilities().updateTeam(facility);
            }
            return staff;
        });
        root = session();
        poolId = root.poolMonitoring.listPools().get(0).getId();
        onEdt(() -> {
            Messages.setLocale(Locale.ENGLISH);
            list = new PoolListPanel();
            listController = new PoolListController(root.poolMonitoring, list, (pool, refresh) -> { });
            listController.refresh();
        });
    }

    @AfterEach
    void resetLanguage() throws Exception {
        onEdt(() -> Messages.setLocale(Locale.ENGLISH));
    }

    @ParameterizedTest
    @CsvSource({
        "PH,5.99,true", "PH,6.0,false", "PH,9.0,false", "PH,9.01,true",
        "FREE_CHLORINE,0,true", "FREE_CHLORINE,0.01,false",
        "FREE_CHLORINE,4.99,false", "FREE_CHLORINE,5.0,true",
        "ALKALINITY,39.99,true", "ALKALINITY,40,false", "ALKALINITY,200,false",
        "ALKALINITY,200.01,true", "CYANURIC_ACID,0,false", "CYANURIC_ACID,74.99,false",
        "CYANURIC_ACID,75,true", "CALCIUM_HARDNESS,49.99,true",
        "CALCIUM_HARDNESS,50,false", "CALCIUM_HARDNESS,899,false", "CALCIUM_HARDNESS,899.01,true"
    })
    void donePersistsBoundaryReadingsAndReportsOnlyBreachedParameters(
            PoolParameter parameter, String text, boolean concerning) throws Exception {
        onEdt(() -> {
            var form = form();
            fill(form);
            field(form, parameter.property()).setText(text);
            button(form, "done").doClick();
            assertTrue(popups.isEmpty());
            assertEquals(1, closed);
            assertEquals(1, count("PoolMeasurements"));
            assertEquals(concerning ? 1 : 0, count("Tickets"));
            assertEquals(concerning ? 1 : 0, count("TicketComments"));
            var reopened = session();
            var measurement = reopened.poolMonitoring.latestMeasurement(poolId).orElseThrow();
            assertEquals(new BigDecimal(text), measurement.readings().valueOf(parameter));
            assertTrue(labels(list).contains(Messages.text("pool.status." + (concerning ? "ATTENTION" : "ACCEPTABLE"))));
            if (concerning) {
                var ticket = reopened.tickets.listMyTickets(employee.getId()).get(0);
                assertEquals(TicketType.POOL_WATER, ticket.getType());
                var reports = reopened.tickets.listComments(ticket.getId(), employee.getId());
                assertEquals(1, reports.size());
                assertTrue(reports.get(0).getText().contains(PoolTexts.parameter(parameter) + ": " + text));
                assertEquals(1, measurement.readings().concerningParameters().size());
            }
        });
    }

    @ParameterizedTest
    @ValueSource(strings = { "en", "es" })
    void mistakenInputCorrectionRepeatReportsAndAcceptableFollowupSurviveReopening(String language) throws Exception {
        onEdt(() -> {
            Messages.setLocale(Locale.forLanguageTag(language));
            list.retranslate();
            var first = form();
            fill(first);
            field(first, "ph").setText("15");
            field(first, "ph").postActionEvent();
            assertEquals(1, popups.size());
            assertTrue(popups.get(0).contains(Messages.text("pool.input.ph")));
            assertEquals(0, count("PoolMeasurements"));
            assertEquals(0, count("Tickets"));
            field(first, "ph").setText("10,0");
            button(first, "done").doClick();
            assertEquals(1, closed);
            assertEquals(1, count("Tickets"));
            assertTrue(labels(list).contains(Messages.text("pool.status.ATTENTION")));

            root.clock.set(LocalDateTime.of(2026, 11, 9, 10, 31), ZoneOffset.UTC);
            var repeat = form();
            assertTrue(repeat.texts().values().stream().allMatch(String::isEmpty), "Do not resubmit previous readings implicitly");
            fill(repeat);
            field(repeat, "freeChlorine").setText("0");
            button(repeat, "done").doClick();
            assertEquals(2, count("PoolMeasurements"));
            assertEquals(1, count("Tickets"));
            assertEquals(2, count("TicketComments"));

            root.clock.set(LocalDateTime.of(2026, 11, 9, 10, 32), ZoneOffset.UTC);
            var normal = form();
            fill(normal);
            button(normal, "done").doClick();
            assertEquals(3, closed);
            assertEquals(3, count("PoolMeasurements"));
            assertEquals(1, count("Tickets"));
            assertEquals(2, count("TicketComments"));
            assertTrue(labels(list).contains(Messages.text("pool.status.ACCEPTABLE")));

            var reopened = session();
            assertTrue(reopened.poolMonitoring.latestMeasurement(poolId).orElseThrow()
                    .readings().concerningParameters().isEmpty());
            var ticket = reopened.tickets.listMyTickets(employee.getId()).get(0);
            assertEquals(TicketStatus.ASSIGNED, ticket.getStatus(), "Normal readings do not close maintenance tickets");
            var reports = reopened.tickets.listComments(ticket.getId(), employee.getId());
            assertEquals(2, reports.size());
            assertTrue(reports.get(0).getText().contains("pH: 10.0"));
            assertTrue(reports.get(1).getText().contains("Free chlorine: 0 ppm"));
            assertEquals(1, popups.size(), "Concerning readings must not be treated as typing mistakes");
        });
    }

    @Test
    void cancellingAConcerningDraftCreatesNeitherMeasurementNorTicket() throws Exception {
        onEdt(() -> {
            var form = form();
            fill(form);
            field(form, "ph").setText("10");
            field(form, "ph").postActionEvent();
            button(form, "cancel").doClick();
            assertEquals(1, closed);
            assertTrue(popups.isEmpty());
            assertEquals(0, count("PoolMeasurements"));
            assertEquals(0, count("Tickets"));
            assertTrue(labels(list).contains(Messages.text("pool.status.UNMEASURED")));
        });
    }

    @Test
    void poolReassignmentWhileTheFormIsOpenRejectsSaveWithoutLosingTheDraft() throws Exception {
        onEdt(() -> {
            var form = form();
            fill(form);
            field(form, "ph").setText("10");
            commands.execute(work -> {
                long team = work.forWorkTeams().create("Replacement pool team");
                var pool = work.forFacilities().findById(poolId).orElseThrow();
                pool.setWorkTeamId(team);
                work.forFacilities().updateTeam(pool);
                return null;
            });
            button(form, "done").doClick();
            assertTrue(labels(form).contains(Messages.text("denied.ANOTHER_TEAM")));
            assertEquals("10", field(form, "ph").getText());
            assertEquals(0, closed);
            assertEquals(0, count("PoolMeasurements"));
            assertEquals(0, count("Tickets"));
            listController.refresh();
            assertTrue(labels(list).contains(Messages.text("pool.list.empty")));
            button(form, "cancel").doClick();
            assertEquals(1, closed);
        });
    }

    @Test
    void actualReportStorageFailureRetainsTheDraftAndRetrySavesExactlyOnce() throws Exception {
        try (var connection = database.getConnection(); var statement = connection.createStatement()) {
            statement.execute("create trigger RejectAcceptanceReport before insert on TicketComments "
                    + "begin select raise(abort, 'simulated report storage failure'); end");
        }
        onEdt(() -> {
            var form = form();
            fill(form);
            field(form, "ph").setText("10");
            button(form, "done").doClick();
            assertEquals(0, closed);
            assertEquals(0, count("PoolMeasurements"));
            assertEquals(0, count("Tickets"));
            assertEquals(0, count("TicketHistory"));
            assertEquals("10", field(form, "ph").getText());
            assertTrue(labels(form).contains(Messages.text("pool.error.save")));
            assertTrue(labels(list).contains(Messages.text("pool.status.UNMEASURED")));
            try (var connection = database.getConnection(); var statement = connection.createStatement()) {
                statement.execute("drop trigger RejectAcceptanceReport");
            }
            button(form, "done").doClick();
            assertEquals(1, closed);
            assertEquals(1, count("PoolMeasurements"));
            assertEquals(1, count("Tickets"));
            assertEquals(1, count("TicketComments"));
            assertTrue(labels(list).contains(Messages.text("pool.status.ATTENTION")));
        });
    }

    private PoolFormPanel form() {
        var panel = new PoolFormPanel("Swimming pool");
        new PoolFormController(root.poolMonitoring, root.session, poolId, panel,
                popups::add, () -> closed++, listController::refresh);
        return panel;
    }

    private CompositionRoot session() {
        var result = new CompositionRoot(commands);
        result.session.login(Principal.fromEmployee(new User(1, 1, employee.getPersonId(), "employee", Role.OPERATOR), employee.getId()));
        result.clock.set(LocalDateTime.of(2026, 11, 9, 10, 30), ZoneOffset.UTC);
        return result;
    }

    private void fill(PoolFormPanel form) {
        field(form, "ph").setText("7.2");
        field(form, "freeChlorine").setText("1");
        field(form, "alkalinity").setText("100");
        field(form, "cyanuricAcid").setText("40");
        field(form, "calciumHardness").setText("200");
    }

    private int count(String table) throws SQLException {
        try (var connection = database.getConnection(); var statement = connection.createStatement();
                var rows = statement.executeQuery("select count(*) from " + table)) {
            assertTrue(rows.next());
            return rows.getInt(1);
        }
    }

    private static JTextField field(Container panel, String name) {
        return components(panel).stream().filter(JTextField.class::isInstance).map(JTextField.class::cast)
                .filter(component -> name.equals(component.getName())).findFirst().orElseThrow();
    }

    private static JButton button(Container panel, String name) {
        return components(panel).stream().filter(JButton.class::isInstance).map(JButton.class::cast)
                .filter(component -> name.equals(component.getName())).findFirst().orElseThrow();
    }

    private static List<String> labels(Container panel) {
        return components(panel).stream().filter(JLabel.class::isInstance).map(JLabel.class::cast)
                .map(JLabel::getText).toList();
    }

    private static List<Component> components(Container container) {
        var result = new ArrayList<Component>();
        for (Component component : container.getComponents()) {
            result.add(component);
            if (component instanceof Container child)
                result.addAll(components(child));
        }
        return result;
    }

    private static void onEdt(CheckedAction action) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try {
                action.run();
            } catch (Exception error) {
                throw new AssertionError(error);
            }
        });
    }

    @FunctionalInterface
    private interface CheckedAction {
        void run() throws Exception;
    }
}
