package ips103.app.persistence.sql.impl.gateway;

import static org.junit.jupiter.api.Assertions.*;

import java.sql.DriverManager;
import java.sql.Connection;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import ips103.app.domain.entity.LeaveRequest;
import ips103.app.domain.value.LeaveRequestStatus;
import ips103.app.domain.value.LeaveRequestType;

class LeaveRequestGatewayTest {
    @ParameterizedTest
    @EnumSource(LeaveRequestType.class)
    void preservesCategoryForSingleDaysAndRanges(LeaveRequestType type) throws Exception {
        try (var connection = requestDatabase()) {
            var gateway = new LeaveRequestGateway();
            var start = LocalDate.of(2026, 10, 19);
            for (int duration : new int[] { 0, 4 }) {
                var date = start.plusDays(duration * 7L);
                var request = new LeaveRequest(0, 0, 1, date, date.plusDays(duration),
                        LeaveRequestStatus.PENDING, type);
                gateway.insert(connection, request);

                var stored = gateway.findByEmployee(connection, 1).stream()
                        .filter(row -> row.getId() == request.getId()).findFirst().orElseThrow();
                assertEquals(request, stored);
                assertEquals(java.util.List.of(request), gateway.findOverlapping(connection, 1, request));
            }
        }
    }

    private static Connection requestDatabase() throws Exception {
        Class.forName("org.sqlite.JDBC");
        var connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        try (var statement = connection.createStatement()) {
            statement.execute("CREATE TABLE LeaveRequests (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "version INTEGER NOT NULL DEFAULT 1, employeeId INTEGER NOT NULL, "
                    + "startDate TEXT NOT NULL, endDate TEXT NOT NULL, status TEXT NOT NULL, "
                    + "type TEXT NOT NULL CHECK (type IN ('PERSONAL', 'VACATION')))");
        }
        return connection;
    }

    @Test
    void cancellationChecksOwnerVersionAndPendingStatus() throws Exception {
        try (var connection = requestDatabase()) {
            var gateway = new LeaveRequestGateway();
            var date = LocalDate.of(2026, 10, 19);
            var pending = new LeaveRequest(0, 0, 1, date, date, LeaveRequestStatus.PENDING, LeaveRequestType.PERSONAL);
            var approved = new LeaveRequest(0, 0, 1, date, date, LeaveRequestStatus.APPROVED, LeaveRequestType.VACATION);
            gateway.insert(connection, pending);
            gateway.insert(connection, approved);

            assertFalse(gateway.deletePending(connection, 2, pending.getId(), pending.getVersion()));
            assertFalse(gateway.deletePending(connection, 1, pending.getId(), pending.getVersion() + 1));
            assertFalse(gateway.deletePending(connection, 1, approved.getId(), approved.getVersion()));
            assertEquals(2, gateway.findByEmployee(connection, 1).size());
            assertTrue(gateway.deletePending(connection, 1, pending.getId(), pending.getVersion()));
            assertFalse(gateway.deletePending(connection, 1, pending.getId(), pending.getVersion()));
            assertEquals(approved.getId(), gateway.findByEmployee(connection, 1).get(0).getId());
            assertEquals(1, gateway.findOverlapping(connection, 1, pending).size());
        }
    }
}
