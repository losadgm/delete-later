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
 * Command that lists the tickets an employee opened or reported.
 */
@RequiresPermission(Permission.VIEW_OWN_TICKETS)
public class ListMyTickets implements Command<List<Ticket>>, RequiresSelf {
    private final long employeeId;

    /**
     * Creates the command.
     *
     * @param employeeId employee who opened or reported the tickets.
     */
    public ListMyTickets(long employeeId) {
        assert employeeId > 0 : "employee id must be positive: " + employeeId;

        this.employeeId = employeeId;
    }

    /**
     * Lists the tickets the employee opened or reported.
     *
     * @param work operations available during the command.
     * @return the tickets.
     */
    @Override
    public List<Ticket> execute(UnitOfWork work) {
        return work.forTickets().findByAuthorOrReporter(employeeId);
    }

    /** {@inheritDoc} */
    @Override
    public Owner owner() {
        return Owner.fromEmployeeId(employeeId);
    }
}
