package ips103.app.service.ticket.impl.command;

import java.util.List;

import ips103.app.domain.entity.Ticket;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;

/**
 * Command that lists the most recently created tickets that are not closed,
 * of every facility, for the administrator.
 */
@RequiresPermission(Permission.MANAGE_TICKETS)
public class ListLatestTickets implements Command<List<Ticket>> {
    private final int howMany;

    /**
     * Creates the command.
     *
     * @param howMany how many tickets to list at most.
     */
    public ListLatestTickets(int howMany) {
        assert howMany > 0 : "how many must be positive: " + howMany;

        this.howMany = howMany;
    }

    /**
     * Lists the latest unclosed tickets.
     *
     * @param work operations available during the command.
     * @return the tickets, newest first, empty if there are none.
     */
    @Override
    public List<Ticket> execute(UnitOfWork work) {
        return work.forTickets().findLatestUnclosed(howMany);
    }
}