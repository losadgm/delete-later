package ips103.app.persistence.memory;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ips103.app.domain.entity.LeaveRequest;
import ips103.app.domain.value.LeaveRequestStatus;
import ips103.app.persistence.Employees;
import ips103.app.persistence.LeaveRequests;

/** In-memory PTO requests for use cases executed without a database. */
public final class InMemoryLeaveRequests implements LeaveRequests {
    private final Map<Long, LeaveRequest> byId = new LinkedHashMap<>();
    private long nextId = 1;
    private final Employees employees;

    InMemoryLeaveRequests(Employees employees) {
        this.employees = employees;
    }

    @Override
    public List<LeaveRequest> findAll() {
        return byId.values().stream()
                .sorted(Comparator.comparing((LeaveRequest request) -> request.getStatus() != LeaveRequestStatus.PENDING)
                        .thenComparing(Comparator.comparingLong(LeaveRequest::getId).reversed()))
                .flatMap(request -> employees.findById(request.getEmployeeId()).stream()
                        .map(employee -> new LeaveRequest(request.getId(), request.getVersion(), employee.getId(),
                                request.getStartDate(), request.getEndDate(), request.getStatus(), request.getType(),
                                employee.getName(), employee.getSurname())))
                .toList();
    }

    @Override
    public boolean decidePending(long requestId, int version, LeaveRequestStatus decision) {
        if (decision != LeaveRequestStatus.APPROVED && decision != LeaveRequestStatus.DENIED)
            throw new IllegalArgumentException("Decision must be APPROVED or DENIED");
        LeaveRequest request = byId.get(requestId);
        if (request == null || request.getVersion() != version || request.getStatus() != LeaveRequestStatus.PENDING)
            return false;
        request.setStatus(decision);
        request.setVersion(version + 1);
        return true;
    }

    @Override
    public LeaveRequest save(LeaveRequest request) {
        request.setId(nextId++);
        request.setVersion(1);
        byId.put(request.getId(), copy(request));
        return request;
    }

    @Override
    public List<LeaveRequest> findByEmployee(long employeeId) {
        return byId.values().stream()
                .filter(request -> request.getEmployeeId() == employeeId)
                .sorted(Comparator.comparing(LeaveRequest::getStartDate).reversed()
                        .thenComparing(Comparator.comparingLong(LeaveRequest::getId).reversed()))
                .map(InMemoryLeaveRequests::copy).toList();
    }

    @Override
    public List<LeaveRequest> findOverlapping(long employeeId, LeaveRequest range) {
        return findByEmployee(employeeId).stream()
                .filter(request -> !request.getStartDate().isAfter(range.getEndDate())
                        && !request.getEndDate().isBefore(range.getStartDate()))
                .sorted(Comparator.comparing(LeaveRequest::getStartDate).thenComparingLong(LeaveRequest::getId))
                .toList();
    }

    @Override
    public boolean deletePending(long employeeId, long requestId, int version) {
        LeaveRequest request = byId.get(requestId);
        if (request == null || request.getEmployeeId() != employeeId || request.getVersion() != version
                || request.getStatus() != LeaveRequestStatus.PENDING)
            return false;
        byId.remove(requestId);
        return true;
    }

    Map<Long, LeaveRequest> snapshot() {
        Map<Long, LeaveRequest> snapshot = new LinkedHashMap<>();
        byId.forEach((id, request) -> snapshot.put(id, copy(request)));
        return snapshot;
    }

    void restore(Map<Long, LeaveRequest> snapshot) {
        byId.clear();
        snapshot.forEach((id, request) -> byId.put(id, copy(request)));
        nextId = byId.keySet().stream().mapToLong(Long::longValue).max().orElse(0) + 1;
    }

    private static LeaveRequest copy(LeaveRequest request) {
        return new LeaveRequest(request.getId(), request.getVersion(), request.getEmployeeId(),
                request.getStartDate(), request.getEndDate(), request.getStatus(), request.getType());
    }
}
