package ips103.app.service.ticket.impl.command;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;

import ips103.app.domain.entity.Employee;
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
 * Command with which the administrator gives a ticket to another employee. An
 * {@code OPEN} ticket becomes {@code ASSIGNED}; any other status is kept.
 */
@RequiresPermission(Permission.MANAGE_TICKETS)
public class ReassignTicket implements Command<Ticket>, RequiresSelf {
    private final long ticketId;
    private final long assigneeId;
    private final long adminId;
    private final Clock clock;

    /**
     * Creates the command.
     *
     * @param ticketId   ticket to reassign.
     * @param assigneeId employee who takes the ticket.
     * @param adminId    employee of the administrator who makes the change.
     * @param clock      clock that gives the current date and time.
     */
    public ReassignTicket(long ticketId, long assigneeId, long adminId, Clock clock) {
        assert ticketId > 0 : "ticket id must be positive: " + ticketId;
        assert assigneeId > 0 : "assignee id must be positive: " + assigneeId;
        assert adminId > 0 : "admin id must be positive: " + adminId;

        this.ticketId = ticketId;
        this.assigneeId = assigneeId;
        this.adminId = adminId;
        this.clock = clock;
    }

    /**
     * Checks the ticket can go to the employee, changes its assignee (and its
     * status if it was {@code OPEN}) and records the changes in the audit trail.
     *
     * @param work operations available during the command.
     * @return the reassigned ticket.
     * @throws BusinessException if the ticket or the employee do not exist, the
     *                           employee is not active, the ticket is closed or
     *                           it is already assigned to that employee.
     */
    @Override
    public Ticket execute(UnitOfWork work) throws BusinessException {
        Tickets tickets = work.forTickets();
        Ticket ticket = BusinessChecks.requirePresent(tickets.findById(ticketId),
                "Ticket " + ticketId + " does not exist");
        Employee assignee = BusinessChecks.requirePresent(work.forEmployees().findById(assigneeId),
                "Employee " + assigneeId + " does not exist");

        if (!assignee.isActive())
            throw new BusinessException("Employee " + assigneeId + " is not active");
        if (ticket.getStatus() == TicketStatus.CLOSED)
            throw new BusinessException("Ticket " + ticketId + " is closed and cannot be reassigned");
        if (Objects.equals(ticket.getAssigneeId(), assigneeId))
            throw new BusinessException("Ticket " + ticketId + " is already assigned to that employee");

        LocalDateTime now = LocalDateTime.now(clock);
        Long previous = ticket.getAssigneeId();
        boolean wasOpen = ticket.getStatus() == TicketStatus.OPEN;
        ticket.setAssigneeId(assigneeId);
        if (wasOpen)
            ticket.setStatus(TicketStatus.ASSIGNED);
        ticket.setUpdatedAt(now);
        tickets.update(ticket);

        tickets.addHistoryEntry(new TicketHistoryEntry(0, ticketId, adminId, "assignee",
                previous == null ? null : previous.toString(), String.valueOf(assigneeId), now));
        if (wasOpen)
            tickets.addHistoryEntry(new TicketHistoryEntry(0, ticketId, adminId, "status",
                    TicketStatus.OPEN.name(), TicketStatus.ASSIGNED.name(), now));
        return ticket;
    }

    /** {@inheritDoc} */
    @Override
    public Owner owner() {
        return Owner.fromEmployeeId(adminId);
    }
}