package ips103.app.service.ticket.impl.command;

import java.util.List;

import ips103.app.domain.entity.Ticket;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;

/**
 * Command that lists the tickets assigned to an employee.
 */
@RequiresPermission(Permission.VIEW_OWN_TICKETS)
public class ListAssignedTickets implements Command<List<Ticket>>, RequiresSelf {
    private final long employeeId;

    /**
     * Creates the command.
     *
     * @param employeeId employee the tickets are assigned to.
     */
    public ListAssignedTickets(long employeeId) {
        assert employeeId > 0 : "employee id must be positive: " + employeeId;

        this.employeeId = employeeId;
    }

    /**
     * Lists the tickets assigned to the employee.
     *
     * @param work operations available during the command.
     * @return the tickets.
     */
    @Override
    public List<Ticket> execute(UnitOfWork work) {
        return work.forTickets().findByAssignee(employeeId);
    }

    /** {@inheritDoc} */
    @Override
    public Owner owner() {
        return Owner.fromEmployeeId(employeeId);
    }
}
