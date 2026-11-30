package ips103.app.persistence.sql.impl;

import java.sql.Connection;
import java.util.List;

import ips103.app.domain.entity.LeaveRequest;
import ips103.app.domain.value.LeaveRequestStatus;
import ips103.app.persistence.LeaveRequests;
import ips103.app.persistence.sql.impl.gateway.LeaveRequestGateway;

/**
 * Implementation of the {@link LeaveRequests} contract over the database.
 */
public final class SqlLeaveRequests implements LeaveRequests {
    private final Connection connection;
    private final LeaveRequestGateway requests = new LeaveRequestGateway();

    /**
     * Creates the repository bound to an open connection.
     *
     * @param connection open connection of the transaction in progress.
     */
    public SqlLeaveRequests(Connection connection) {
        assert connection != null : "connection cannot be null";
        this.connection = connection;
    }

    /** {@inheritDoc} */
    @Override
    public List<LeaveRequest> findAll() {
        return requests.findAll(connection);
    }

    /** {@inheritDoc} */
    @Override
    public boolean decidePending(long requestId, int version, LeaveRequestStatus decision) {
        return requests.decidePending(connection, requestId, version, decision);
    }

    /** {@inheritDoc} */
    @Override
    public LeaveRequest save(LeaveRequest request) {
        requests.insert(connection, request);
        return request;
    }

    /** {@inheritDoc} */
    @Override
    public List<LeaveRequest> findByEmployee(long employeeId) {
        return requests.findByEmployee(connection, employeeId);
    }

    /** {@inheritDoc} */
    @Override
    public List<LeaveRequest> findOverlapping(long employeeId, LeaveRequest request) {
        return requests.findOverlapping(connection, employeeId, request);
    }
    /** {@inheritDoc} */
    @Override
    public boolean deletePending(long employeeId, long requestId, int version) {
        return requests.deletePending(connection, employeeId, requestId, version);
    }
}

