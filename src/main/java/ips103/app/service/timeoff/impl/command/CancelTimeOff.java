package ips103.app.service.timeoff.impl.command;

import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that cancels a pending PTO request of an employee.
 */
@RequiresPermission(Permission.CANCEL_TIME_OFF)
public final class CancelTimeOff implements Command<Boolean>, RequiresSelf {
    private final long employeeId;
    private final long requestId;
    private final int version;

    /**
     * Creates the command.
     *
     * @param employeeId employee that owns the request.
     * @param requestId  id of the request to cancel.
     * @param version    version the request had when it was read.
     */
    public CancelTimeOff(long employeeId, long requestId, int version) {
        assert employeeId > 0 : "employee id must be positive: " + employeeId;
        assert requestId > 0 : "request id must be positive: " + requestId;
        this.employeeId = employeeId;
        this.requestId = requestId;
        this.version = version;
    }

    /** {@inheritDoc} */
    @Override
    public Owner owner() {
        return Owner.fromEmployeeId(employeeId);
    }

    /**
     * Deletes the request if it is still pending and belongs to the employee.
     *
     * @param work operations available during the command.
     * @return {@code true} once the request is deleted.
     * @throws BusinessException if the request no longer exists or has changed.
     */
    @Override
    public Boolean execute(UnitOfWork work) throws BusinessException {
        BusinessChecks.check(work.forLeaveRequests().deletePending(employeeId, requestId, version),
                "requestId", "timeOff.request.missing");
        return true;
    }
}
