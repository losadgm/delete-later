package ips103.app.persistence.sql.impl.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.value.EmployeeCriteria;
import ips103.app.domain.value.WorkdayType;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.SqlEmployees;
import ips103.app.persistence.sql.impl.SqlWorkTeams;
import ips103.app.persistence.sql.impl.utils.Database;

/**
 * Integration tests of the employee gateway against the database.
 */
class EmployeeGatewayTest {
    private Database database;
    private Connection connection;
    private EmployeeGateway gateway;

    @BeforeEach
    void createTheDatabase() {
        database = new Database();
        database.createDatabase();
        database.loadData();
        connection = database.getConnection();
        gateway = new EmployeeGateway();
    }

    @AfterEach
    void closeTheConnection() throws Exception {
        if (connection != null)
            connection.close();
    }

    @Test
    void storesAndReadsTheTwoLinesOfTheAddress() {
        Employee employee = employee();
        employee.setAddressLine2("Flat 2");

        long id = insert(employee);

        Employee found = gateway.findById(connection, id).orElseThrow();
        assertEquals("12345678Z", found.getNif());
        assertEquals("Ada", found.getName());
        assertEquals("Lovelace", found.getSurname());
        assertEquals("ada@example.com", found.getEmail());
        assertEquals("Baker Street 221B", found.getAddressLine1());
        assertEquals("Flat 2", found.getAddressLine2());
        assertEquals(1, found.getVersion(), "the insert assigns the initial version");
        assertTrue(found.isActive());
        assertEquals(employee.getScheduleId(), found.getScheduleId());
    }

    @Test
    void keepsThePersonalDataInThePersonOfTheEmployee() throws SQLException {
        Employee employee = employee();

        long id = insert(employee);

        assertTrue(employee.getPersonId() > 0, "saving the employee saves its person");
        assertEquals(1, employee.getPersonVersion());
        try (Statement statement = connection.createStatement();
                ResultSet person = statement.executeQuery("SELECT p.nif, p.email FROM People p JOIN Employees e"
                        + " ON e.personId = p.id WHERE e.id = " + id)) {
            assertTrue(person.next(), "the employee points at its person");
            assertEquals("12345678Z", person.getString("nif"));
            assertEquals("ada@example.com", person.getString("email"));
        }
    }

    @Test
    void rejectsAnUpdateOfPersonalDataThatChangedSinceTheyWereRead() throws SQLException {
        long id = insert(employee());
        Employee employee = gateway.findById(connection, id).orElseThrow();
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("UPDATE People SET email = 'lovelace@example.com', version = version + 1"
                    + " WHERE id = " + employee.getPersonId());
        }
        employee.setAddressLine1("Baker Street 221C");

        assertThrows(PersistenceException.class, () -> employees().update(employee),
                "the personal data changed through another role since they were read");
    }

    @Test
    void readsAnEmployeeWithoutTheSecondLineOfTheAddress() {
        long id = insert(employee());

        Employee found = gateway.findById(connection, id).orElseThrow();
        assertEquals("", found.getAddressLine2());
    }

    @Test
    void readsAnEmployeeThatDoesNotExist() {
        assertTrue(gateway.findById(connection, 99).isEmpty());
    }

    @Test
    void findsAnEmployeeByItsNif() {
        long id = insert(employee());

        Employee found = gateway.findByNif(connection, "12345678Z").orElseThrow();

        assertEquals(id, found.getId());
        assertEquals("Baker Street 221B", found.getAddressLine1());
    }

    @Test
    void findsTheEmploymentOfAPerson() {
        Employee saved = employees().save(employee());

        assertEquals(saved.getId(), gateway.findByPersonId(connection, saved.getPersonId()).orElseThrow().getId());
        assertTrue(gateway.findByPersonId(connection, saved.getPersonId() + 1).isEmpty(),
                "a person who is not employed has no employment");
    }

    @Test
    void findsNoEmployeeWithAnUnknownNif() {
        insert(employee());

        assertTrue(gateway.findByNif(connection, "12345678A").isEmpty());
    }

    @Test
    void updatesTheAddressAndItsVersion() {
        long id = insert(employee());
        Employee employee = gateway.findById(connection, id).orElseThrow();
        employee.setAddressLine1("Baker Street 221C");
        employee.setAddressLine2("Flat 3");

        employees().update(employee);

        Employee found = gateway.findById(connection, id).orElseThrow();
        assertEquals("Baker Street 221C", found.getAddressLine1());
        assertEquals("Flat 3", found.getAddressLine2());
        assertEquals(2, found.getVersion());
    }

    @Test
    void clearsTheSecondLineOfTheAddress() {
        Employee employee = employee();
        employee.setAddressLine2("Flat 2");
        long id = insert(employee);
        Employee stored = gateway.findById(connection, id).orElseThrow();
        stored.setAddressLine2("");

        employees().update(stored);

        assertEquals("", gateway.findById(connection, id).orElseThrow().getAddressLine2());
    }

    @Test
    void readsAnEmployeeThatWasDeRegistered() {
        long id = insert(employee());
        Employee employee = gateway.findById(connection, id).orElseThrow();

        gateway.deactivate(connection, employee);

        Employee found = gateway.findById(connection, id).orElseThrow();
        assertFalse(found.isActive());
        assertEquals(2, found.getVersion());
    }

    @Test
    void reactivatesAnEmployeeThatWasDeRegistered() {
        long id = insert(employee());
        Employee employee = gateway.findById(connection, id).orElseThrow();
        gateway.deactivate(connection, employee);
        Employee deRegistered = gateway.findById(connection, id).orElseThrow();

        deRegistered.setActive(true);
        employees().update(deRegistered);

        Employee found = gateway.findById(connection, id).orElseThrow();
        assertTrue(found.isActive());
        assertEquals(3, found.getVersion(), "the version grows on each update");
    }

    @Test
    void findsTheActiveEmployeesOfAWorkTeam() {
        long teamId = new SqlWorkTeams(connection).create("Team A");
        long otherTeamId = new SqlWorkTeams(connection).create("Team B");
        Employee member = employee();
        member.setWorkTeamId(teamId);
        long memberId = insert(member);
        Employee other = employee();
        other.setNif("11111111H");
        other.setEmail("grace@example.com");
        other.setName("Grace");
        other.setWorkTeamId(otherTeamId);
        insert(other);

        List<Employee> members = gateway.findActiveByWorkTeam(connection, teamId);

        assertEquals(1, members.size());
        assertEquals(memberId, members.get(0).getId());
    }

    @Test
    void findsNoActiveEmployeeInATeamWhereEverybodyIsDeRegistered() {
        long teamId = new SqlWorkTeams(connection).create("Team A");
        Employee member = employee();
        member.setWorkTeamId(teamId);
        long memberId = insert(member);
        gateway.deactivate(connection, gateway.findById(connection, memberId).orElseThrow());

        assertTrue(gateway.findActiveByWorkTeam(connection, teamId).isEmpty());
    }

    @Test
    void enablesTheForeignKeysOnTheConnection() throws Exception {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("PRAGMA foreign_keys")) {
            assertTrue(result.next());
            assertEquals(1, result.getInt(1), "the foreign keys must be enforced");
        }
    }

    @Test
    void rejectsAWorkPeriodOfANonExistentSchedule() throws Exception {
        try (Statement statement = connection.createStatement()) {
            assertThrows(SQLException.class, () -> statement.executeUpdate(
                    "INSERT INTO WorkPeriods(scheduleId, day, startTime, endTime) VALUES (99, 'MONDAY', '08:00', '16:00')"));
        }
    }

    @Test
    void pagesTheEmployeesSortedByName() {
        Employee ada = employee();
        insert(ada);
        Employee grace = employee();
        grace.setNif("11111111H");
        grace.setName("Grace");
        insert(grace);

        EmployeeCriteria criteria = new EmployeeCriteria();
        criteria.setSort(EmployeeCriteria.SortableColumns.NAME);
        List<Employee> firstPage = gateway.findPage(connection, criteria, 0, 2);
        List<Employee> secondPage = gateway.findPage(connection, criteria, 2, 2);

        assertEquals(2, firstPage.size());
        assertEquals("12345678Z", firstPage.get(0).getNif(), "Ada comes first");
        assertEquals("11111111H", firstPage.get(1).getNif(), "then Grace");
        assertEquals(1, secondPage.size());
        assertEquals("00000000T", secondPage.get(0).getNif(), "and the system administrator last");
        assertEquals(3, gateway.count(connection, criteria));
    }

    @Test
    void searchesTheEmployeesByNif() {
        insert(employee());

        EmployeeCriteria criteria = new EmployeeCriteria();
        criteria.setText("12345678Z");

        assertEquals(1, gateway.count(connection, criteria));
        assertEquals("12345678Z", gateway.findPage(connection, criteria, 0, 10).get(0).getNif());
    }

    @Test
    void filtersTheEmployeesByWorkdayType() {
        Employee partTime = employee();
        partTime.setNif("11111111H");
        partTime.setScheduleId(schedule(WorkdayType.PART_TIME));
        insert(partTime);
        insert(employee());

        EmployeeCriteria criteria = new EmployeeCriteria();
        criteria.setWorkdayType(Optional.of(WorkdayType.PART_TIME));

        assertEquals(1, gateway.count(connection, criteria), "only the part-time employee");
        assertEquals("11111111H", gateway.findPage(connection, criteria, 0, 10).get(0).getNif());
    }

    @Test
    void filtersTheEmployeesByStatus() {
        long id = insert(employee());
        gateway.deactivate(connection, gateway.findById(connection, id).orElseThrow());

        EmployeeCriteria activeOnly = new EmployeeCriteria();
        activeOnly.setStatus(EmployeeCriteria.Status.ACTIVE);
        assertEquals(1, gateway.count(connection, activeOnly), "the employee of the initial data is still active");

        EmployeeCriteria inactiveOnly = new EmployeeCriteria();
        inactiveOnly.setStatus(EmployeeCriteria.Status.INACTIVE);
        assertEquals(1, gateway.count(connection, inactiveOnly));
        assertEquals("12345678Z", gateway.findPage(connection, inactiveOnly, 0, 10).get(0).getNif());
    }

    @Test
    void sortsTheEmployeesByNameDescending() {
        Employee grace = employee();
        grace.setNif("11111111H");
        grace.setName("Grace");
        insert(grace);

        EmployeeCriteria criteria = new EmployeeCriteria();
        criteria.setSort(EmployeeCriteria.SortableColumns.NAME);
        criteria.setAscending(false);

        List<Employee> page = gateway.findPage(connection, criteria, 0, 10);

        assertEquals(2, page.size());
        assertEquals("00000000T", page.get(0).getNif(), "the system administrator of the initial data comes first");
        assertEquals("Grace", page.get(1).getName());
    }

    private long schedule(WorkdayType workdayType) {
        Schedule schedule = new Schedule();
        schedule.setWorkdayType(workdayType);
        return new ScheduleGateway().insert(connection, schedule);
    }

    /** Saves an employee as the application does: its person first, then the employment. */
    private long insert(Employee employee) {
        return employees().save(employee).getId();
    }

    private SqlEmployees employees() {
        return new SqlEmployees(connection);
    }

    private static Employee employee() {
        Employee employee = new Employee();
        employee.setNif("12345678Z");
        employee.setName("Ada");
        employee.setSurname("Lovelace");
        employee.setEmail("ada@example.com");
        employee.setAddressLine1("Baker Street 221B");
        employee.setScheduleId(1);
        return employee;
    }
}
