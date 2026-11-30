package ips103.app.service.timeoff.impl.command;

import java.util.List;

import ips103.app.domain.entity.LeaveRequest;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;

/** Lists all requests across employees: pending first, then decided; newest submissions first in each group. */
@RequiresPermission(Permission.VIEW_ALL_TIME_OFF)
public final class FindAllTimeOffRequests implements Command<List<LeaveRequest>> {
    /** {@inheritDoc} */
    @Override
    public List<LeaveRequest> execute(UnitOfWork work) {
        return work.forLeaveRequests().findAll();
    }
}
