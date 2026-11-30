package ips103.app.persistence.sql.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.User;
import ips103.app.domain.entity.WorkTeam;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.utils.Database;
import ips103.app.service.auth.session.Principal;
import ips103.app.service.exceptions.BusinessException;
import java.util.List;

class SqlWorkTeamsTest {
    @TempDir
    Path temporary;
    private Database database;
    private SqlCommandExecutor commands;

    @BeforeEach
    void setUp() {
        String url = "jdbc:sqlite:" + temporary.resolve("teams.db");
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
                    throw new PersistenceException("Cannot open test database", error);
                }
            }
        };
        database.createDatabase();
        database.loadData();
        commands = new SqlCommandExecutor(database);
    }

    @Test
    void findsATeamByItsId() throws Exception {
        long team = commands.execute(work -> work.forWorkTeams().create("Team Indoor"));

        assertEquals("Team Indoor", commands.execute(work -> work.forWorkTeams().findById(team)).orElseThrow()
                .getName());
        assertTrue(commands.execute(work -> work.forWorkTeams().findById(team + 1)).isEmpty());
    }

    @Test
    void persistsTeamAndFacilityAssignment() throws Exception {
        long team = commands.execute(work -> {
            long id = work.forWorkTeams().create("New team");
            var facility = work.forFacilities().findAll().get(0);
            facility.setWorkTeamId(id);
            work.forFacilities().updateTeam(facility);
            return id;
        });
        commands.execute(work -> {
            assertTrue(work.forWorkTeams().nameExists("NEW TEAM"));
            assertEquals(team, work.forFacilities().findAll().get(0).getWorkTeamId());
            return null;
        });
    }
    @Test
    void findsATeamByIdAndNothingForAnUnknownId() throws Exception {
        long team = commands.execute(work -> work.forWorkTeams().create("Gym team"));

        commands.execute(work -> {
            assertEquals("Gym team", work.forWorkTeams().findById(team).orElseThrow().getName());
            assertTrue(work.forWorkTeams().findById(team + 1000).isEmpty());
            return null;
        });
    }
    
    @Test
    void listsEveryTeam() throws Exception {
        commands.execute(work -> {
            work.forWorkTeams().create("Pool team");
            work.forWorkTeams().create("Gym team");
            return null;
        });

        commands.execute(work -> {
            List<String> names = work.forWorkTeams().findAll().stream().map(WorkTeam::getName).toList();
            assertTrue(names.containsAll(List.of("Gym team", "Pool team")));
            return null;
        });
    }

    @Test
    void rollsBackTeamAndAssignmentWhenLaterOperationFails() throws Exception {
        Long previous = commands.execute(work -> work.forFacilities().findAll().get(0).getWorkTeamId());
        assertThrows(BusinessException.class, () -> commands.execute(work -> {
            long team = work.forWorkTeams().create("Rolled back");
            var facility = work.forFacilities().findAll().get(0);
            facility.setWorkTeamId(team);
            work.forFacilities().updateTeam(facility);
            throw new BusinessException("Abort");
        }));
        commands.execute(work -> {
            assertEquals(false, work.forWorkTeams().nameExists("Rolled back"));
            assertEquals(previous, work.forFacilities().findAll().get(0).getWorkTeamId());
            return null;
        });
    }

    @Test
    void rejectsStaleFacilityVersion() throws Exception {
        var stale = commands.execute(work -> work.forFacilities().findAll().get(0));
        commands.execute(work -> {
            work.forFacilities().updateTeam(work.forFacilities().findById(stale.getId()).orElseThrow());
            return null;
        });
        assertThrows(PersistenceException.class, () -> commands.execute(work -> {
            work.forFacilities().updateTeam(stale);
            return null;
        }));
    }

    @Test
    void createsTeamThroughServiceWithRealEmployeeSchedulesAndNullableFacility() throws Exception {
        CompositionRoot root = prepareUnassignedCandidates();
        var employees = root.employees.listActiveEmployees();
        var hall = root.tickets.listFacilities().stream().filter(facility -> facility.getName().equals("Free hall"))
                .findFirst().orElseThrow();
        assertNull(hall.getWorkTeamId());
        var created = root.workTeams.create(employees.stream().map(employee -> employee.getId()).toList(),
                List.of(hall.getId()));
        commands.execute(work -> {
            assertTrue(work.forWorkTeams().nameExists(created.name()));
            assertEquals(created.id(), work.forFacilities().findById(hall.getId()).orElseThrow().getWorkTeamId());
            for (var employee : employees)
                assertEquals(created.id(),
                        work.forEmployees().findById(employee.getId()).orElseThrow().getWorkTeamId());
            return null;
        });
    }

    @Test
    void facilityWriteFailureRollsBackTeamAndPreviouslyWrittenEmployees() throws Exception {
        CompositionRoot root = prepareUnassignedCandidates();
        List<Long> employees = root.employees.listActiveEmployees().stream().map(employee -> employee.getId()).toList();
        var hall = root.tickets.listFacilities().stream().filter(facility -> facility.getName().equals("Free hall"))
                .findFirst().orElseThrow();
        try (Connection connection = database.getConnection(); var statement = connection.createStatement()) {
            statement.execute("CREATE TRIGGER fail_assignment BEFORE UPDATE OF workTeamId ON Facilities "
                    + "BEGIN SELECT RAISE(ABORT, 'simulated write failure'); END");
        }
        assertThrows(PersistenceException.class, () -> root.workTeams.create(employees, List.of(hall.getId())));
        commands.execute(work -> {
            assertNull(work.forFacilities().findById(hall.getId()).orElseThrow().getWorkTeamId());
            for (long id : employees)
                assertNull(work.forEmployees().findById(id).orElseThrow().getWorkTeamId());
            return null;
        });
        try (Connection connection = database.getConnection();
                var statement = connection.createStatement();
                var result = statement.executeQuery("SELECT COUNT(*) FROM WorkTeams")) {
            assertTrue(result.next());
            assertEquals(0, result.getInt(1));
        }
    }

    private CompositionRoot prepareUnassignedCandidates() throws Exception {
        // Test data only: add the schedules a team needs to cover the week and an
        // unassigned facility.
        addEmployee("Lee", "12345678Z", "FULL_TIME", "08:00", "16:00",
                List.of("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY"));
        addEmployee("Sam", "87654321X", "PART_TIME", "16:00", "20:00",
                List.of("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY"));
        addEmployee("Kim", "23456789D", "PART_TIME", "16:00", "20:00",
                List.of("TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY"));
        try (Connection connection = database.getConnection(); var statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO Facilities(code, name) VALUES ('free-hall', 'Free hall')");
        }
        CompositionRoot root = new CompositionRoot(commands);
        root.session.login(Principal.fromEmployee(new User(1, 1, 0, "user", User.Role.ADMIN), 1));
        return root;
    }

    private void addEmployee(String name, String nif, String workdayType, String start, String end,
            List<String> days) throws SQLException {
        try (Connection connection = database.getConnection(); var statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO Schedules(workdayType) VALUES ('" + workdayType + "')");
            statement.executeUpdate("INSERT INTO People(nif,name,surname,email,addressLine1) "
                    + "VALUES ('" + nif + "','" + name + "','Test','" + name.toLowerCase() + "@example.com',"
                    + "'Street 1')");
            statement.executeUpdate("INSERT INTO Employees(personId,scheduleId) "
                    + "VALUES ((SELECT MAX(id) FROM People),(SELECT MAX(id) FROM Schedules))");
            for (String day : days)
                statement.executeUpdate("INSERT INTO WorkPeriods(scheduleId,day,startTime,endTime) "
                        + "SELECT MAX(id),'" + day + "','" + start + "','" + end + "' FROM Schedules");
        }
    }
}
