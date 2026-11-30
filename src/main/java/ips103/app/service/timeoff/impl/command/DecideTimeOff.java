package ips103.app.service.timeoff.impl.command;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import ips103.app.domain.entity.LeaveRequest;
import ips103.app.domain.value.LeaveRequestStatus;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;

/** Saves an administrator's decision only while the request is still pending and unchanged. */
@RequiresPermission(Permission.DECIDE_TIME_OFF)
public final class DecideTimeOff implements Command<Boolean> {
    private final long requestId;
    private final int version;
    private final LeaveRequestStatus decision;
    private final Map<Long, Integer> confirmedConflicts;

    /** Creates a grant or denial for the version displayed to the administrator. */
    public DecideTimeOff(long requestId, int version, LeaveRequestStatus decision) {
        this(requestId, version, decision, null);
    }

    /** A supplied preview must still match when the write transaction checks coverage. */
    public DecideTimeOff(long requestId, int version, LeaveRequestStatus decision,
            List<LeaveRequest> confirmedConflicts) {
        assert requestId > 0 : "request id must be positive: " + requestId;
        assert version > 0 : "version must be positive: " + version;
        if (decision != LeaveRequestStatus.APPROVED && decision != LeaveRequestStatus.DENIED)
            throw new IllegalArgumentException("Decision must be APPROVED or DENIED");
        this.requestId = requestId;
        this.version = version;
        this.decision = decision;
        this.confirmedConflicts = confirmedConflicts == null ? null : versions(confirmedConflicts);
    }

    /** {@inheritDoc} */
    @Override
    public Boolean execute(UnitOfWork work) throws BusinessException {
        BusinessChecks.check(work.forLeaveRequests().decidePending(requestId, version, decision),
                "requestId", "timeOff.request.missing");
        if (decision == LeaveRequestStatus.APPROVED) {
            // Write first: SQLite serializes competing approvals before reading coverage.
            // Any failed check rolls the entire decision back through the executor.
            var requests = work.forLeaveRequests().findAll();
            var selected = TimeOffReviewChecks.selected(requests, requestId, version + 1, decision);
            BusinessChecks.check(TimeOffReviewChecks.coverage(work, selected, requests.stream()
                    .filter(r -> r.getStatus() == LeaveRequestStatus.APPROVED).toList()));
            var conflicts = TimeOffReviewChecks.conflicts(work, selected, requests);
            BusinessChecks.check(confirmedConflicts == null || confirmedConflicts.equals(versions(conflicts)),
                    "requestId", "timeOff.review.changed");
            for (var conflict : conflicts)
                BusinessChecks.check(work.forLeaveRequests().decidePending(conflict.getId(),
                        conflict.getVersion(), LeaveRequestStatus.DENIED), "requestId", "timeOff.request.missing");
        }
        return true;
    }

    private static Map<Long, Integer> versions(List<LeaveRequest> requests) {
        return requests.stream().collect(Collectors.toUnmodifiableMap(
                LeaveRequest::getId, LeaveRequest::getVersion));
    }
}
