package ips103.app.service.timeoff.impl.command;

import java.util.List;
import ips103.app.domain.entity.LeaveRequest;
import ips103.app.domain.value.LeaveRequestStatus;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;

/** Read-only preview; approval repeats these checks within its write transaction. */
@RequiresPermission(Permission.DECIDE_TIME_OFF)
public final class PreviewTimeOffGrant implements Command<List<LeaveRequest>> {
    private final long requestId;
    private final int version;

    public PreviewTimeOffGrant(long requestId, int version) {
        this.requestId = requestId;
        this.version = version;
    }

    @Override
    public List<LeaveRequest> execute(UnitOfWork work) throws BusinessException {
        var requests = work.forLeaveRequests().findAll();
        var selected = TimeOffReviewChecks.selected(requests, requestId, version, LeaveRequestStatus.PENDING);
        BusinessChecks.check(TimeOffReviewChecks.coverage(work, selected, requests.stream()
                .filter(r -> r.getStatus() == LeaveRequestStatus.APPROVED).toList()));
        return TimeOffReviewChecks.conflicts(work, selected, requests);
    }
}
