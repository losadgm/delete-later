package ips103.app.service.ticket.impl.command;

import java.util.List;

import ips103.app.domain.entity.Ticket;
import ips103.app.domain.entity.TicketHistoryEntry;
import ips103.app.persistence.Tickets;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.ticket.impl.command.utils.TicketAccess;

/**
 * Command that reads the audit trail of a ticket, for its author, whoever
 * reported a duplicate of it and its assignee (the same people who can read its
 * comments).
 */
@RequiresPermission(Permission.VIEW_OWN_TICKETS)
public class ListTicketHistory implements Command<List<TicketHistoryEntry>>, RequiresSelf {
    private final long ticketId;
    private final long employeeId;

    /**
     * Creates the command.
     *
     * @param ticketId   ticket whose history is read.
     * @param employeeId employee that wants to see it.
     */
    public ListTicketHistory(long ticketId, long employeeId) {
        assert ticketId > 0 : "ticket id must be positive: " + ticketId;
        assert employeeId > 0 : "employee id must be positive: " + employeeId;

        this.ticketId = ticketId;
        this.employeeId = employeeId;
    }

    /**
     * Checks the employee is related to the ticket and reads its history.
     *
     * @param work operations available during the command.
     * @return the entries of the history, oldest first.
     * @throws BusinessException if the ticket does not exist or the employee is
     *                           not related to it.
     */
    @Override
    public List<TicketHistoryEntry> execute(UnitOfWork work) throws BusinessException {
        Tickets tickets = work.forTickets();
        Ticket ticket = tickets.findById(ticketId)
                .orElseThrow(() -> new BusinessException("Ticket " + ticketId + " does not exist"));

        TicketAccess.requireParticipant(tickets, ticket, employeeId);
        return tickets.findHistory(ticketId);
    }

    /** {@inheritDoc} */
    @Override
    public Owner owner() {
        return Owner.fromEmployeeId(employeeId);
    }
}
