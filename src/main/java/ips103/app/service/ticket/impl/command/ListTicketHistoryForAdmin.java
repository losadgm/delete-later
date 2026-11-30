package ips103.app.service.ticket.impl.command;

import java.util.List;

import ips103.app.domain.entity.TicketHistoryEntry;
import ips103.app.persistence.Tickets;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that reads the audit trail of any ticket, for the administrator, who
 * does not need to be related to it.
 */
@RequiresPermission(Permission.MANAGE_TICKETS)
public class ListTicketHistoryForAdmin implements Command<List<TicketHistoryEntry>> {
    private final long ticketId;

    /**
     * Creates the command.
     *
     * @param ticketId ticket whose history is read.
     */
    public ListTicketHistoryForAdmin(long ticketId) {
        assert ticketId > 0 : "ticket id must be positive: " + ticketId;

        this.ticketId = ticketId;
    }

    /**
     * Checks the ticket exists and reads its history.
     *
     * @param work operations available during the command.
     * @return the entries of the history, oldest first.
     * @throws BusinessException if the ticket does not exist.
     */
    @Override
    public List<TicketHistoryEntry> execute(UnitOfWork work) throws BusinessException {
        Tickets tickets = work.forTickets();
        BusinessChecks.requirePresent(tickets.findById(ticketId), "Ticket " + ticketId + " does not exist");
        return tickets.findHistory(ticketId);
    }
}