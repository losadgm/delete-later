package ips103.app.persistence.sql.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.User.Role;
import ips103.app.domain.entity.User;
import ips103.app.domain.value.EmployeeCriteria;
import ips103.app.domain.value.WorkdayType;
import ips103.app.persistence.Users;
import ips103.app.persistence.sql.impl.utils.Database;

/**
 * Integration tests of the users repository against the database: the storage
 * of
 * a user, the read in growing batches and the search.
 */
class SqlUsersTest {
    private Database database;
    private Connection connection;
    private Users users;
    private SqlEmployees employees;

    @BeforeEach
    void createTheDatabase() {
        database = new Database();
        database.createDatabase();
        database.loadData();
        connection = database.getConnection();
        users = new SqlUsers(connection);
        employees = new SqlEmployees(connection);
    }

    @AfterEach
    void closeTheConnection() throws Exception {
        if (connection != null)
            connection.close();
    }

    @Test
    void readsTheAdministratorOfTheInitialData() {
        List<User> found = users.findMore(new EmployeeCriteria(), Optional.empty(), 10);

        assertEquals(1, found.size());
        assertEquals(Role.ADMIN, found.get(0).getRole(), "the employee of the initial data is the administrator");
        assertEquals("admin", found.get(0).getUsername());
    }

    @Test
    void readsTheUsersInGrowingBatches() throws SQLException {
        linkUserTo(employee("11111111H", "Grace", "Hopper", "grace@example.com"), Role.OPERATOR);
        linkUserTo(employee("33333333P", "Linus", "Torvalds", "linus@example.com"), Role.OPERATOR);
        linkUserTo(employee("44444444B", "Barbara", "Liskov", "barbara@example.com"), Role.OPERATOR);

        List<User> first = users.findMore(new EmployeeCriteria(), Optional.empty(), 2);
        List<User> second = users.findMore(new EmployeeCriteria(), Optional.of(lastOf(first)), 2);
        List<User> third = users.findMore(new EmployeeCriteria(), Optional.of(lastOf(second)), 2);

        assertEquals(List.of(1L, 2L), ids(first), "the read starts at the first user");
        assertEquals(List.of(3L, 4L), ids(second), "the batch follows the last user read");
        assertTrue(third.isEmpty(), "there is no user after the last one");
    }

    @Test
    void searchesTheTextOfTheCriteria() throws SQLException {
        linkUserTo(employee("11111111H", "Grace", "Hopper", "grace@example.com"), Role.OPERATOR);

        assertEquals(1, found(byText("hopper")).size(), "the surname of the employee is searched");
        assertEquals(1, found(byText("GRACE@EXAMPLE")).size(), "the search ignores the case");
        assertEquals(1, found(byText("00000000T")).size(), "the nif of the employee is searched too");
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("UPDATE Users SET username = 'g.hopper' WHERE username = 'grace'");
        }
        assertEquals("g.hopper", found(byText("g.hop")).get(0).getUsername(), "the username is searched too");
        assertTrue(found(byText("nobody")).isEmpty());
    }

    @Test
    void rejectsARepeatedOrAnEmptyUsername() throws SQLException {
        long grace = employee("11111111H", "Grace", "Hopper", "grace@example.com");
        long linus = employee("33333333P", "Linus", "Torvalds", "linus@example.com");
        try (Statement statement = connection.createStatement()) {
            assertThrows(SQLException.class, () -> statement.executeUpdate("INSERT INTO Users(personId, username,"
                    + " role) SELECT personId, 'admin', 'OPERATOR' FROM Employees WHERE id = " + grace),
                    "two accounts cannot share a username");
            assertThrows(SQLException.class, () -> statement.executeUpdate("INSERT INTO Users(personId, username,"
                    + " role) SELECT personId, '  ', 'OPERATOR' FROM Employees WHERE id = " + linus),
                    "an account needs a username");
        }
    }

    @Test
    void ignoresTheRestOfTheCriteria() throws SQLException {
        linkUserTo(employee("11111111H", "Grace", "Hopper", "grace@example.com"), Role.OPERATOR);

        EmployeeCriteria byWorkdayType = new EmployeeCriteria();
        byWorkdayType.setWorkdayType(Optional.of(WorkdayType.PART_TIME));
        EmployeeCriteria byStatus = new EmployeeCriteria();
        byStatus.setStatus(EmployeeCriteria.Status.INACTIVE);

        assertEquals(2, found(byWorkdayType).size(), "the workday type of the criteria is not used");
        assertEquals(2, found(byStatus).size(), "the state of the criteria is not used");
    }

    private List<User> found(EmployeeCriteria criteria) {
        return users.findMore(criteria, Optional.empty(), 10);
    }

    @Test
    void listsTheAccountOfAMemberToo() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO People(nif,name,surname,email,addressLine1)"
                    + " VALUES ('55555555K','Alan','Turing','alan@example.com','Street 1')");
            statement.executeUpdate("INSERT INTO Users(personId, username, role) SELECT MAX(id), 'alan', 'MEMBER'"
                    + " FROM People");
        }

        List<User> found = users.findMore(new EmployeeCriteria(), Optional.empty(), 10);

        assertEquals(List.of("admin", "alan"), found.stream().map(User::getUsername).toList(),
                "the account of a person who is not an employee is listed too");
    }

    private static EmployeeCriteria byText(String text) {
        EmployeeCriteria criteria = new EmployeeCriteria();
        criteria.setText(text);
        return criteria;
    }

    /**
     * Gives the person of the employee an account named like their email, as the
     * scripts that load the data do.
     */
    private void linkUserTo(long employeeId, Role role) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO Users(personId, username, role) SELECT e.personId,"
                    + " substr(p.email, 1, instr(p.email, '@') - 1), '" + role.name() + "' FROM Employees e"
                    + " JOIN People p ON p.id = e.personId WHERE e.id = " + employeeId);
        }
    }

    private long employee(String nif, String name, String surname, String email) {
        Employee employee = new Employee();
        employee.setNif(nif);
        employee.setName(name);
        employee.setSurname(surname);
        employee.setEmail(email);
        employee.setAddressLine1("Street 1");
        employee.setScheduleId(1);
        return employees.save(employee).getId();
    }

    private static List<Long> ids(List<User> users) {
        return users.stream().map(User::getId).toList();
    }

    private static User lastOf(List<User> users) {
        return users.get(users.size() - 1);
    }
}
