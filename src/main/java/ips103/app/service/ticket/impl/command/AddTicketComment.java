package ips103.app.service.ticket.impl.command;

import java.time.Clock;
import java.time.LocalDateTime;

import ips103.app.domain.entity.Ticket;
import ips103.app.domain.entity.TicketComment;
import ips103.app.domain.entity.TicketHistoryEntry;
import ips103.app.domain.value.TicketCommentType;
import ips103.app.domain.value.TicketStatus;
import ips103.app.persistence.Tickets;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.ticket.impl.command.utils.TicketAccess;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that adds a comment to a ticket. If the ticket was pending a
 * response,
 * the comment returns it to {@code ASSIGNED}.
 */
@RequiresPermission(Permission.COMMENT_TICKET)
public class AddTicketComment implements Command<Ticket>, RequiresSelf {
    private final long ticketId;
    private final long employeeId;
    private final String text;
    private final Clock clock;

    /**
     * Creates the command.
     *
     * @param ticketId   ticket to comment on.
     * @param employeeId employee that writes the comment.
     * @param text       text of the comment.
     * @param clock      clock that gives the current date and time.
     */
    public AddTicketComment(long ticketId, long employeeId, String text, Clock clock) {
        assert ticketId > 0 : "ticket id must be positive: " + ticketId;
        assert employeeId > 0 : "employee id must be positive: " + employeeId;

        this.ticketId = ticketId;
        this.employeeId = employeeId;
        this.text = text;
        this.clock = clock;
    }

    /**
     * Checks the employee can comment, saves the comment and, if the ticket was
     * waiting for a response, returns it to {@code ASSIGNED}.
     *
     * @param work operations available during the command.
     * @return the ticket, with its status updated if the comment changed it.
     * @throws BusinessException if the ticket does not exist, the employee cannot
     *                           comment on it, it is closed or the text is blank.
     */
    @Override
    public Ticket execute(UnitOfWork work) throws BusinessException {
        Tickets tickets = work.forTickets();
        Ticket ticket = BusinessChecks.requirePresent(tickets.findById(ticketId),
                "Ticket " + ticketId + " does not exist");

        TicketAccess.requireAuthorOrReporter(tickets, ticket, employeeId);
        if (ticket.getStatus() == TicketStatus.CLOSED)
            throw new BusinessException("Ticket " + ticketId + " is closed and accepts no comments");
        if (text == null || text.isBlank())
            throw new BusinessException("The comment cannot be empty");

        LocalDateTime now = LocalDateTime.now(clock);
        tickets.addComment(new TicketComment(0, ticketId, employeeId, TicketCommentType.COMMENT, text, now));
        if (ticket.getStatus() == TicketStatus.PENDING_RESPONSE) {
            ticket.setStatus(TicketStatus.ASSIGNED);
            ticket.setUpdatedAt(now);
            tickets.update(ticket);
            tickets.addHistoryEntry(new TicketHistoryEntry(0, ticketId, employeeId, "status",
                    TicketStatus.PENDING_RESPONSE.name(), TicketStatus.ASSIGNED.name(), now));
        }
        return ticket;
    }

    /** {@inheritDoc} */
    @Override
    public Owner owner() {
        return Owner.fromEmployeeId(employeeId);
    }
}
