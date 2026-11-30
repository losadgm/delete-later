package ips103.app.persistence.sql.impl.gateway;

import java.sql.Connection;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.List;

import org.apache.commons.dbutils.QueryRunner;
import org.apache.commons.dbutils.ResultSetHandler;
import org.apache.commons.dbutils.handlers.ScalarHandler;

import ips103.app.domain.entity.LeaveRequest;
import ips103.app.domain.value.LeaveRequestStatus;
import ips103.app.domain.value.LeaveRequestType;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.utils.SqlQueries;
import lombok.SneakyThrows;

/**
 * Table Data Gateway of the {@code LeaveRequests} table.
 */
public class LeaveRequestGateway {
    private static final int INITIAL_VERSION = 1;

    private static final String SQL_INSERT = SqlQueries.get("leaveRequest.insert");
    private static final String SQL_FIND_BY_EMPLOYEE = SqlQueries.get("leaveRequest.findByEmployee");
    private static final String SQL_FIND_OVERLAPPING = SqlQueries.get("leaveRequest.findOverlappingByEmployee");

    private final QueryRunner runner = new QueryRunner();

    /** Returns pending requests before decided requests, newest submissions first in each group. */
    @SneakyThrows
    public List<LeaveRequest> findAll(Connection connection) {
        return runner.query(connection, SqlQueries.get("leaveRequest.findAll"), result -> {
            List<LeaveRequest> requests = new java.util.ArrayList<>();
            while (result.next()) {
                LeaveRequest request = map(result);
                request.setEmployeeName(result.getString("employeeName"));
                request.setEmployeeSurname(result.getString("employeeSurname"));
                requests.add(request);
            }
            return requests;
        });
    }

    /** Atomically decides a pending request only if the displayed version still matches. */
    @SneakyThrows
    public boolean decidePending(Connection connection, long requestId, int version, LeaveRequestStatus decision) {
        if (decision != LeaveRequestStatus.APPROVED && decision != LeaveRequestStatus.DENIED)
            throw new IllegalArgumentException("Decision must be APPROVED or DENIED");
        return runner.update(connection, SqlQueries.get("leaveRequest.decidePending"),
                decision.name(), requestId, version) == 1;
    }

    /**
     * Inserts a request and returns the id assigned by the database.
     *
     * @param connection open transaction connection.
     * @param request    request to insert.
     * @return generated id.
     */
    @SneakyThrows
    public long insert(Connection connection, LeaveRequest request) {
        check(request);
        Number id = runner.insert(connection, SQL_INSERT, new ScalarHandler<Number>(),
                request.getEmployeeId(), request.getStartDate().toString(), request.getEndDate().toString(),
                request.getStatus().name(), request.getType().name());
        if (id == null)
            throw new PersistenceException("The database did not generate an id for the leave request");
        request.setId(id.longValue());
        request.setVersion(INITIAL_VERSION);
        return id.longValue();
    }

    /**
     * Returns requests of an employee.
     *
     * @param connection open transaction connection.
     * @param employeeId employee id.
     * @return requests ordered by start date descending.
     */
    @SneakyThrows
    public List<LeaveRequest> findByEmployee(Connection connection, long employeeId) {
        assert employeeId > 0 : "employee id must be positive: " + employeeId;
        return runner.query(connection, SQL_FIND_BY_EMPLOYEE, rows(), employeeId);
    }

    /**
     * Returns requests that overlap a range.
     *
     * @param connection open transaction connection.
     * @param employeeId employee id.
     * @param request    range to compare against.
     * @return overlapping requests.
     */
    @SneakyThrows
    public List<LeaveRequest> findOverlapping(Connection connection, long employeeId, LeaveRequest request) {
        assert employeeId > 0 : "employee id must be positive: " + employeeId;
        check(request);
        return runner.query(connection, SQL_FIND_OVERLAPPING, rows(), employeeId,
                request.getEndDate().toString(), request.getStartDate().toString());
    }

    /** Deletes a pending request with matching ownership and version. */
    @SneakyThrows
    public boolean deletePending(Connection connection, long employeeId, long requestId, int version) {
        return runner.update(connection, SqlQueries.get("leaveRequest.deletePending"),
                employeeId, requestId, version) == 1;
    }

    private static ResultSetHandler<List<LeaveRequest>> rows() {
        return result -> {
            List<LeaveRequest> requests = new java.util.ArrayList<>();
            while (result.next())
                requests.add(map(result));
            return requests;
        };
    }

    private static LeaveRequest map(ResultSet row) throws java.sql.SQLException {
        LeaveRequest request = new LeaveRequest();
        request.setId(row.getLong("id"));
        request.setVersion(row.getInt("version"));
        request.setEmployeeId(row.getLong("employeeId"));
        request.setStartDate(LocalDate.parse(row.getString("startDate")));
        request.setEndDate(LocalDate.parse(row.getString("endDate")));
        request.setStatus(LeaveRequestStatus.valueOf(row.getString("status")));
        request.setType(LeaveRequestType.valueOf(row.getString("type")));
        return request;
    }

    private static void check(LeaveRequest request) {
        assert request != null : "request cannot be null";
        assert request.getEmployeeId() > 0 : "employee id must be positive: " + request.getEmployeeId();
        assert request.getStartDate() != null : "start date cannot be null";
        assert request.getEndDate() != null : "end date cannot be null";
        assert request.getStatus() != null : "status cannot be null";
        assert request.getType() != null : "type cannot be null";
    }
}
