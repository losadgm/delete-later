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
 * Command that closes a ticket with a resolution. The ticket goes from
 * {@code ASSIGNED} to {@code CLOSED}.
 */
@RequiresPermission(Permission.RESOLVE_TICKET)
public class CloseTicket implements Command<Ticket>, RequiresSelf {
    private final long ticketId;
    private final long employeeId;
    private final String resolution;
    private final Clock clock;

    /**
     * Creates the command.
     *
     * @param ticketId   ticket to close.
     * @param employeeId employee the ticket is assigned to, who closes it.
     * @param resolution how the problem was solved.
     * @param clock      clock that gives the current date and time.
     */
    public CloseTicket(long ticketId, long employeeId, String resolution, Clock clock) {
        assert ticketId > 0 : "ticket id must be positive: " + ticketId;
        assert employeeId > 0 : "employee id must be positive: " + employeeId;

        this.ticketId = ticketId;
        this.employeeId = employeeId;
        this.resolution = resolution;
        this.clock = clock;
    }

    /**
     * Checks the ticket can be closed by the employee, changes its status, and
     * keeps the resolution and the change.
     *
     * @param work operations available during the command.
     * @return the closed ticket.
     * @throws BusinessException if the ticket does not exist, is not assigned to
     *                           the employee, is not in {@code ASSIGNED} status or
     *                           the resolution is blank.
     */
    @Override
    public Ticket execute(UnitOfWork work) throws BusinessException {
        Tickets tickets = work.forTickets();
        Ticket ticket = BusinessChecks.requirePresent(tickets.findById(ticketId),
                "Ticket " + ticketId + " does not exist");

        TicketAccess.requireAssignee(ticket, employeeId);
        if (ticket.getStatus() != TicketStatus.ASSIGNED)
            throw new BusinessException("Ticket " + ticketId + " is not in ASSIGNED status");
        if (resolution == null || resolution.isBlank())
            throw new BusinessException("A ticket cannot be closed without a resolution");

        LocalDateTime now = LocalDateTime.now(clock);
        ticket.setStatus(TicketStatus.CLOSED);
        ticket.setUpdatedAt(now);
        tickets.update(ticket);

        tickets.addComment(new TicketComment(0, ticketId, employeeId, TicketCommentType.RESOLUTION,
                resolution, now));
        tickets.addHistoryEntry(new TicketHistoryEntry(0, ticketId, employeeId, "status",
                TicketStatus.ASSIGNED.name(), TicketStatus.CLOSED.name(), now));
        return ticket;
    }

    /** {@inheritDoc} */
    @Override
    public Owner owner() {
        return Owner.fromEmployeeId(employeeId);
    }
}
