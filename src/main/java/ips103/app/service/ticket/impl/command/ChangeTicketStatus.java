package ips103.app.service.ticket.impl.command;

import java.time.Clock;
import java.time.LocalDateTime;

import ips103.app.domain.entity.Ticket;
import ips103.app.domain.entity.TicketHistoryEntry;
import ips103.app.domain.value.TicketStatus;
import ips103.app.persistence.Tickets;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command with which the administrator changes the status of a ticket to any
 * other one. Going back to {@code OPEN} leaves the ticket without assignee,
 * because an open ticket has nobody responsible yet.
 */
@RequiresPermission(Permission.MANAGE_TICKETS)
public class ChangeTicketStatus implements Command<Ticket>, RequiresSelf {
    private final long ticketId;
    private final TicketStatus status;
    private final long adminId;
    private final Clock clock;

    /**
     * Creates the command.
     *
     * @param ticketId ticket whose status changes.
     * @param status   new status of the ticket.
     * @param adminId  employee of the administrator who makes the change.
     * @param clock    clock that gives the current date and time.
     */
    public ChangeTicketStatus(long ticketId, TicketStatus status, long adminId, Clock clock) {
        assert ticketId > 0 : "ticket id must be positive: " + ticketId;
        assert status != null : "status cannot be null";
        assert adminId > 0 : "admin id must be positive: " + adminId;

        this.ticketId = ticketId;
        this.status = status;
        this.adminId = adminId;
        this.clock = clock;
    }

    /**
     * Checks the ticket can take the new status, changes it and records the
     * changes in the audit trail.
     *
     * @param work operations available during the command.
     * @return the updated ticket.
     * @throws BusinessException if the ticket does not exist, is closed, already
     *                           has that status, or has nobody assigned and the
     *                           new status needs somebody.
     */
    @Override
    public Ticket execute(UnitOfWork work) throws BusinessException {
        Tickets tickets = work.forTickets();
        Ticket ticket = BusinessChecks.requirePresent(tickets.findById(ticketId),
                "Ticket " + ticketId + " does not exist");

        if (ticket.getStatus() == TicketStatus.CLOSED)
            throw new BusinessException("Ticket " + ticketId + " is closed and its status cannot be changed");
        if (ticket.getStatus() == status)
            throw new BusinessException("Ticket " + ticketId + " is already in that status");
        if (status != TicketStatus.OPEN && ticket.getAssigneeId() == null)
            throw new BusinessException("Ticket " + ticketId
                    + " has nobody assigned: reassign it before changing its status");

        LocalDateTime now = LocalDateTime.now(clock);
        TicketStatus previousStatus = ticket.getStatus();
        Long previousAssignee = ticket.getAssigneeId();
        ticket.setStatus(status);
        if (status == TicketStatus.OPEN)
            ticket.setAssigneeId(null);
        ticket.setUpdatedAt(now);
        tickets.update(ticket);

        tickets.addHistoryEntry(new TicketHistoryEntry(0, ticketId, adminId, "status",
                previousStatus.name(), status.name(), now));
        if (status == TicketStatus.OPEN && previousAssignee != null)
            tickets.addHistoryEntry(new TicketHistoryEntry(0, ticketId, adminId, "assignee",
                    previousAssignee.toString(), null, now));
        return ticket;
    }

    /** {@inheritDoc} */
    @Override
    public Owner owner() {
        return Owner.fromEmployeeId(adminId);
    }
}