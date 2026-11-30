package ips103.app.persistence.sql.impl.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Member;
import ips103.app.persistence.sql.impl.SqlEmployees;
import ips103.app.persistence.sql.impl.SqlMembers;
import ips103.app.persistence.sql.impl.utils.Database;

/**
 * Integration tests of the members against the database, and of the person they
 * share with the employees.
 */
class MemberGatewayTest {
    private Database database;
    private Connection connection;
    private SqlMembers members;
    private SqlEmployees employees;

    @BeforeEach
    void createTheDatabase() {
        database = new Database();
        database.createDatabase();
        database.loadData();
        connection = database.getConnection();
        members = new SqlMembers(connection);
        employees = new SqlEmployees(connection);
    }

    @AfterEach
    void closeTheConnection() throws Exception {
        if (connection != null)
            connection.close();
    }

    @Test
    void savesAMemberWithItsPersonalData() {
        Member member = member("12345678Z");

        long id = members.save(member).getId();

        Member found = members.findById(id).orElseThrow();
        assertEquals("12345678Z", found.getNif());
        assertEquals("Grace", found.getName());
        assertEquals("Hopper", found.getSurname());
        assertEquals("grace@example.com", found.getEmail());
        assertEquals("Street 1", found.getAddressLine1());
        assertEquals("", found.getAddressLine2());
        assertEquals(1, found.getVersion(), "the insert assigns the initial version");
        assertTrue(found.getPersonId() > 0, "saving the member saves its person");
    }

    @Test
    void makesAnEmployeeAMemberWithoutCopyingTheirPersonalData() throws SQLException {
        Employee employee = employees.save(employee("12345678Z"));
        int people = count("SELECT COUNT(*) FROM People");

        Member member = members.save(member("12345678Z"));

        assertEquals(employee.getPersonId(), member.getPersonId(), "the employee and the member are one person");
        assertEquals(people, count("SELECT COUNT(*) FROM People"), "no person is added");
        assertEquals(member.getId(), members.findByPersonId(employee.getPersonId()).orElseThrow().getId());
    }

    @Test
    void employsAMemberWithoutCopyingTheirPersonalData() throws SQLException {
        Member member = members.save(member("12345678Z"));
        int people = count("SELECT COUNT(*) FROM People");

        Employee employee = employees.save(employee("12345678Z"));

        assertEquals(member.getPersonId(), employee.getPersonId(), "the member and the employee are one person");
        assertEquals(people, count("SELECT COUNT(*) FROM People"), "no person is added");
    }

    @Test
    void findsNoMembershipForAPersonWhoIsNotAMember() {
        Employee employee = employees.save(employee("12345678Z"));

        assertTrue(members.findByPersonId(employee.getPersonId()).isEmpty());
        assertTrue(members.findById(99).isEmpty());
    }

    private int count(String sql) throws SQLException {
        try (Statement statement = connection.createStatement(); ResultSet result = statement.executeQuery(sql)) {
            result.next();
            return result.getInt(1);
        }
    }

    private static Member member(String nif) {
        Member member = new Member();
        member.setNif(nif);
        member.setName("Grace");
        member.setSurname("Hopper");
        member.setEmail("grace@example.com");
        member.setAddressLine1("Street 1");
        return member;
    }

    private static Employee employee(String nif) {
        Employee employee = new Employee();
        employee.setNif(nif);
        employee.setName("Grace");
        employee.setSurname("Hopper");
        employee.setEmail("grace@example.com");
        employee.setAddressLine1("Street 1");
        employee.setScheduleId(1);
        return employee;
    }
}
