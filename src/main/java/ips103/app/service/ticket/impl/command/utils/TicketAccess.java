package ips103.app.service.ticket.impl.command.utils;

import ips103.app.domain.entity.Ticket;
import ips103.app.persistence.Tickets;
import ips103.app.service.exceptions.AccessDeniedException;
import ips103.app.service.exceptions.AccessDeniedException.Reason;

/**
 * Checks how an employee is related to a ticket before working with it.
 */
public final class TicketAccess {

    private TicketAccess() {
    }

    /**
     * Fails if the employee did not open, report nor was assigned the ticket.
     *
     * @param tickets    repository of the tickets.
     * @param ticket     ticket to work with.
     * @param employeeId employee who works with it.
     * @throws AccessDeniedException if the employee has nothing to do with the
     *                               ticket.
     */
    public static void requireParticipant(Tickets tickets, Ticket ticket, long employeeId)
            throws AccessDeniedException {
        if (!isAssignee(ticket, employeeId) && !isAuthorOrReporter(tickets, ticket, employeeId))
            throw new AccessDeniedException(Reason.NOT_INVOLVED, "Employee " + employeeId + " cannot see ticket " + ticket.getId());
    }

    /**
     * Fails if the employee did not open nor report the ticket.
     *
     * @param tickets    repository of the tickets.
     * @param ticket     ticket to work with.
     * @param employeeId employee who works with it.
     * @throws AccessDeniedException if the employee neither opened nor reported
     *                               the ticket.
     */
    public static void requireAuthorOrReporter(Tickets tickets, Ticket ticket, long employeeId)
            throws AccessDeniedException {
        if (!isAuthorOrReporter(tickets, ticket, employeeId))
            throw new AccessDeniedException(Reason.NOT_INVOLVED, "Employee " + employeeId + " cannot comment on ticket "
                    + ticket.getId());
    }

    /**
     * Fails if the ticket is not assigned to the employee.
     *
     * @param ticket     ticket to work with.
     * @param employeeId employee who works with it.
     * @throws AccessDeniedException if the ticket is assigned to nobody or to
     *                               someone else.
     */
    public static void requireAssignee(Ticket ticket, long employeeId) throws AccessDeniedException {
        if (!isAssignee(ticket, employeeId))
            throw new AccessDeniedException(Reason.NOT_INVOLVED, "Ticket " + ticket.getId() + " is not assigned to employee "
                    + employeeId);
    }

    private static boolean isAssignee(Ticket ticket, long employeeId) {
        return ticket.getAssigneeId() != null && ticket.getAssigneeId() == employeeId;
    }

    private static boolean isAuthorOrReporter(Tickets tickets, Ticket ticket, long employeeId) {
        return ticket.getAuthorId() == employeeId || tickets.isReporter(ticket.getId(), employeeId);
    }
}
