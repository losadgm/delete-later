package ips103.app.persistence;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.LeaveRequest;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.value.LeaveRequestStatus;
import ips103.app.domain.value.LeaveRequestType;
import ips103.app.domain.value.WorkdayType;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.memory.InMemoryUnitOfWork;
import ips103.app.persistence.sql.impl.SqlUnitOfWork;
import ips103.app.persistence.sql.impl.utils.Database;

/** Runs the review contract against both SQL and the service-test repository. */
class LeaveRequestsReviewTest {
    enum Backend { SQL, MEMORY }

    @TempDir
    Path temporary;
    private Connection connection;

    @AfterEach
    void closeConnection() throws SQLException {
        if (connection != null)
            connection.close();
    }

    @ParameterizedTest
    @EnumSource(Backend.class)
    void listsPendingBeforeDecidedWithNewestSubmissionsFirstInEachGroup(Backend backend) throws Exception {
        var work = open(backend);
        var requests = work.forLeaveRequests();
        assertTrue(requests.findAll().isEmpty());
        var john = employee(work, "John", "Doe");
        var jane = employee(work, "Jane", "Smith");
        var late = save(requests, john.getId(), "2027-05-04", LeaveRequestType.VACATION);
        var early = save(requests, jane.getId(), "2020-03-02", LeaveRequestType.PERSONAL);
        var tie = save(requests, john.getId(), "2020-03-02", LeaveRequestType.VACATION);
        var granted = save(requests, john.getId(), "2027-02-01", LeaveRequestType.PERSONAL);
        var denied = save(requests, jane.getId(), "2027-02-02", LeaveRequestType.VACATION);
        assertTrue(requests.decidePending(granted.getId(), granted.getVersion(), LeaveRequestStatus.APPROVED));
        assertTrue(requests.decidePending(denied.getId(), denied.getVersion(), LeaveRequestStatus.DENIED));

        jane.setSurname("Updated");
        jane.setActive(false);
        work.forEmployees().update(jane);

        granted.setStatus(LeaveRequestStatus.APPROVED);
        granted.setVersion(granted.getVersion() + 1);
        denied.setStatus(LeaveRequestStatus.DENIED);
        denied.setVersion(denied.getVersion() + 1);
        assertEquals(List.of(row(tie, john), row(early, jane), row(late, john), row(denied, jane), row(granted, john)),
                requests.findAll());
        // A later submission goes first within the pending group, before all decided requests.
        var newest = save(requests, john.getId(), "2019-01-01", LeaveRequestType.PERSONAL);
        assertEquals(List.of(row(newest, john), row(tie, john), row(early, jane), row(late, john),
                row(denied, jane), row(granted, john)), requests.findAll());
        requests.deletePending(john.getId(), newest.getId(), newest.getVersion());
        assertEquals(3, requests.findByEmployee(john.getId()).size());
        assertEquals(2, requests.findByEmployee(jane.getId()).size());
    }

    @ParameterizedTest
    @EnumSource(Backend.class)
    void decisionsPreserveHistoryAndRejectStaleOrRepeatedActions(Backend backend) throws Exception {
        var work = open(backend);
        var requests = work.forLeaveRequests();
        var owner = employee(work, "John", "Doe");
        for (var decision : List.of(LeaveRequestStatus.APPROVED, LeaveRequestStatus.DENIED)) {
            var request = save(requests, owner.getId(), "2027-05-04", LeaveRequestType.VACATION);
            assertFalse(requests.decidePending(request.getId(), request.getVersion() + 1, decision));
            assertEquals(request, history(requests, request));
            assertTrue(requests.decidePending(request.getId(), request.getVersion(), decision));
            var expected = new LeaveRequest(request.getId(), request.getVersion() + 1, owner.getId(),
                    request.getStartDate(), request.getEndDate(), decision, request.getType());
            assertEquals(expected, history(requests, request));

            var opposite = decision == LeaveRequestStatus.APPROVED
                    ? LeaveRequestStatus.DENIED : LeaveRequestStatus.APPROVED;
            assertFalse(requests.decidePending(request.getId(), request.getVersion(), opposite));
            assertFalse(requests.decidePending(request.getId(), expected.getVersion(), opposite));
            assertFalse(requests.deletePending(owner.getId(), request.getId(), request.getVersion()));
            assertFalse(requests.deletePending(owner.getId(), request.getId(), expected.getVersion()));
            assertEquals(expected, history(requests, request));
            assertEquals(decision, requests.findAll().get(0).getStatus());
            assertEquals(expected.getId(), requests.findAll().get(0).getId());
        }
    }

    @ParameterizedTest
    @EnumSource(Backend.class)
    void cancelledAndMissingRequestsCannotBeDecided(Backend backend) throws Exception {
        var work = open(backend);
        var requests = work.forLeaveRequests();
        var owner = employee(work, "John", "Doe");
        var request = save(requests, owner.getId(), "2027-05-04", LeaveRequestType.PERSONAL);
        assertTrue(requests.deletePending(owner.getId(), request.getId(), request.getVersion()));
        for (var decision : List.of(LeaveRequestStatus.APPROVED, LeaveRequestStatus.DENIED)) {
            assertFalse(requests.decidePending(request.getId(), request.getVersion(), decision));
            assertFalse(requests.decidePending(Long.MAX_VALUE, 1, decision));
        }
        assertTrue(requests.findAll().isEmpty());
        assertTrue(requests.findByEmployee(owner.getId()).isEmpty());
    }

    @ParameterizedTest
    @EnumSource(Backend.class)
    void rejectsNonDecisionStatusesWithoutChangingRequests(Backend backend) throws Exception {
        var work = open(backend);
        var requests = work.forLeaveRequests();
        var owner = employee(work, "John", "Doe");
        var request = save(requests, owner.getId(), "2027-05-04", LeaveRequestType.PERSONAL);
        assertThrows(IllegalArgumentException.class,
                () -> requests.decidePending(request.getId(), request.getVersion(), LeaveRequestStatus.PENDING));
        assertThrows(IllegalArgumentException.class,
                () -> requests.decidePending(request.getId(), request.getVersion(), null));
        assertEquals(request, history(requests, request));
        assertEquals(List.of(row(request, owner)), requests.findAll());
    }

    private UnitOfWork open(Backend backend) throws SQLException {
        if (backend == Backend.MEMORY)
            return new InMemoryUnitOfWork();
        String url = "jdbc:sqlite:" + temporary.resolve("review.db");
        var database = new Database() {
            @Override
            public Connection getConnection() {
                try {
                    var opened = DriverManager.getConnection(url);
                    try (var statement = opened.createStatement()) {
                        statement.execute("PRAGMA foreign_keys = ON");
                    }
                    return opened;
                } catch (SQLException error) {
                    throw new PersistenceException("Cannot open review test database", error);
                }
            }
        };
        database.createDatabase();
        connection = database.getConnection();
        return new SqlUnitOfWork(connection);
    }

    private Employee employee(UnitOfWork work, String name, String surname) {
        var schedule = new Schedule();
        schedule.setWorkdayType(WorkdayType.FULL_TIME);
        work.forSchedules().save(schedule);
        var employee = new Employee();
        employee.setName(name);
        employee.setSurname(surname);
        employee.setNif(name.equals("John") ? "12345678Z" : "87654321X");
        employee.setEmail(name.toLowerCase() + "@example.com");
        employee.setAddressLine1("Test address");
        employee.setScheduleId(schedule.getId());
        return work.forEmployees().save(employee);
    }

    private LeaveRequest save(LeaveRequests requests, long employeeId, String date, LeaveRequestType type) {
        var start = LocalDate.parse(date);
        return requests.save(new LeaveRequest(0, 0, employeeId, start,
                type == LeaveRequestType.VACATION ? start.plusDays(4) : start,
                LeaveRequestStatus.PENDING, type));
    }

    private LeaveRequest row(LeaveRequest request, Employee employee) {
        return new LeaveRequest(request.getId(), request.getVersion(), employee.getId(),
                request.getStartDate(), request.getEndDate(), request.getStatus(), request.getType(),
                employee.getName(), employee.getSurname());
    }

    private LeaveRequest history(LeaveRequests requests, LeaveRequest request) {
        return requests.findByEmployee(request.getEmployeeId()).stream()
                .filter(stored -> stored.getId() == request.getId()).findFirst().orElseThrow();
    }
}
