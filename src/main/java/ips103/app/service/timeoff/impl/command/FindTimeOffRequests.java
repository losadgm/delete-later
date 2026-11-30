package ips103.app.service.timeoff.impl.command;

import java.util.List;

import ips103.app.domain.entity.LeaveRequest;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;

/**
 * Command that returns the PTO requests of an employee.
 */
@RequiresPermission(Permission.VIEW_OWN_TIME_OFF)
public final class FindTimeOffRequests implements Command<List<LeaveRequest>>, RequiresSelf {
    private final long employeeId;

    /**
     * Creates the command.
     *
     * @param employeeId employee whose requests are read.
     */
    public FindTimeOffRequests(long employeeId) {
        assert employeeId > 0 : "employee id must be positive: " + employeeId;
        this.employeeId = employeeId;
    }

    /** {@inheritDoc} */
    @Override
    public Owner owner() {
        return Owner.fromEmployeeId(employeeId);
    }

    /** {@inheritDoc} */
    @Override
    public List<LeaveRequest> execute(UnitOfWork work) {
        return work.forLeaveRequests().findByEmployee(employeeId);
    }
}
