package ips103.app.service.ticket;

import java.util.List;

import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.Ticket;
import ips103.app.domain.entity.TicketComment;
import ips103.app.domain.entity.TicketHistoryEntry;
import ips103.app.domain.value.TicketStatus;
import ips103.app.service.exceptions.BusinessException;

/**
 * Service to open tickets.
 *
 * <p>
 * Any operation can also fail with {@link ips103.app.service.exceptions.UnexpectedException} if the data
 * layer fails.
 */
public interface TicketService {

    /**
     * Opens a ticket. If there is already an open ticket for the same facility,
     * type and day, the employee is added as a reporter of it instead of
     * creating a new one.
     *
     * @param ticket ticket to open, with its facility, type, description and
     *               author already set.
     * @return the opened ticket, or the existing one it was merged into.
     * @throws BusinessException if the ticket breaks a domain rule or its
     *                           facility does not exist.
     */
    Ticket openTicket(Ticket ticket) throws BusinessException;

    /**
     * Lists every facility, so they can be offered when opening a ticket.
     *
     * @return every facility, empty if there are none.
     * @throws BusinessException if the facilities cannot be read.
     */
    List<Facility> listFacilities() throws BusinessException;

        /**
     * Lists the tickets assigned to an employee, newest first.
     *
     * @param employeeId employee the tickets are assigned to.
     * @return the tickets, empty if there are none.
     * @throws BusinessException if the tickets cannot be read.
     */
    List<Ticket> listAssignedTickets(long employeeId) throws BusinessException;

    
    /**
     * Requests more details from the author of a ticket assigned to the
     * employee. The ticket goes to {@code PENDING_RESPONSE}, the request is kept
     * as a comment and the change is recorded in the audit trail.
     *
     * @param ticketId   ticket the details are requested for.
     * @param employeeId employee the ticket is assigned to, who asks.
     * @param message    what the employee needs to know.
     * @return the updated ticket.
     * @throws BusinessException if the ticket does not exist, is not assigned to
     *                           the employee, is not in {@code ASSIGNED} status or
     *                           the message is blank.
     */
    Ticket requestDetails(long ticketId, long employeeId, String message) throws BusinessException;
    
    /**
     * Closes a ticket assigned to the employee. The ticket goes to
     * {@code CLOSED}, the resolution is kept as a comment and the change is
     * recorded in the audit trail.
     *
     * @param ticketId   ticket to close.
     * @param employeeId employee the ticket is assigned to, who closes it.
     * @param resolution how the problem was solved.
     * @return the updated ticket.
     * @throws BusinessException if the ticket does not exist, is not assigned to
     *                           the employee, is not in {@code ASSIGNED} status or
     *                           the resolution is blank.
     */
    Ticket closeTicket(long ticketId, long employeeId, String resolution) throws BusinessException;

    /**
     * Lists the tickets an employee created or reported as a duplicate, even if
     * they are assigned to somebody else. Newest first.
     *
     * @param employeeId employee that created or reported the tickets.
     * @return the tickets, empty if there are none.
     * @throws BusinessException if the tickets cannot be read.
     */
    List<Ticket> listMyTickets(long employeeId) throws BusinessException;

    /**
     * Lists the comments of a ticket, oldest first. Only its author, whoever
     * reported a duplicate of it and its assignee can see them.
     *
     * @param ticketId   ticket whose comments are listed.
     * @param employeeId employee that wants to see them.
     * @return the comments, empty if there are none.
     * @throws BusinessException if the ticket does not exist or the employee is
     *                           not related to it.
     */
    List<TicketComment> listComments(long ticketId, long employeeId) throws BusinessException;

    /**
     * Adds a comment to a ticket. Only its author and whoever reported a
     * duplicate of it can comment, and a closed ticket accepts no comments. If
     * the ticket was waiting for a response ({@code PENDING_RESPONSE}), the
     * comment returns it to {@code ASSIGNED}.
     *
     * @param ticketId   ticket to comment on.
     * @param employeeId employee that writes the comment.
     * @param text       text of the comment.
     * @return the ticket, with its status updated if the comment changed it.
     * @throws BusinessException if the ticket does not exist, the employee cannot
     *                           comment on it, it is closed or the text is blank.
     */
    Ticket addComment(long ticketId, long employeeId, String text) throws BusinessException;

    /**
     * Lists the audit trail of a ticket, oldest first: every status change,
     * assignment and reassignment, who did it and when. Only its author, whoever
     * reported a duplicate of it and its assignee can see it.
     *
     * @param ticketId   ticket whose history is listed.
     * @param employeeId employee that wants to see it.
     * @return the entries of the history, empty if there are none.
     * @throws BusinessException if the ticket does not exist or the employee is
     *                           not related to it.
     */
    List<TicketHistoryEntry> listHistory(long ticketId, long employeeId) throws BusinessException;

    /**
     * Lists the most recently created tickets that are not closed, of every
     * facility, for the administrator. Newest first.
     *
     * @param howMany how many tickets to list at most.
     * @return the tickets, empty if there are none.
     * @throws BusinessException if the tickets cannot be read.
     */
    List<Ticket> listLatestTickets(int howMany) throws BusinessException;

    /**
     * The administrator gives a ticket to another active employee. An
     * {@code OPEN} ticket becomes {@code ASSIGNED}; any other status is kept. The
     * changes are recorded in the audit trail.
     *
     * @param ticketId   ticket to reassign.
     * @param assigneeId employee who takes the ticket.
     * @param adminId    employee of the administrator who makes the change.
     * @return the reassigned ticket.
     * @throws BusinessException if the ticket or the employee do not exist, the
     *                           employee is not active, the ticket is closed or
     *                           it is already assigned to that employee.
     */
    Ticket reassignTicket(long ticketId, long assigneeId, long adminId) throws BusinessException;

    /**
     * Lists the comments of any ticket, oldest first, for the administrator.
     *
     * @param ticketId ticket whose comments are listed.
     * @return the comments, empty if there are none.
     * @throws BusinessException if the ticket does not exist.
     */
    List<TicketComment> listCommentsForAdmin(long ticketId) throws BusinessException;

    /**
     * Lists the audit trail of any ticket, oldest first, for the administrator.
     *
     * @param ticketId ticket whose history is listed.
     * @return the entries of the history, empty if there are none.
     * @throws BusinessException if the ticket does not exist.
     */
    List<TicketHistoryEntry> listHistoryForAdmin(long ticketId) throws BusinessException;

    /**
     * The administrator changes the status of a ticket to any other one, without
     * writing any text. Going back to {@code OPEN} leaves it without assignee.
     * The changes are recorded in the audit trail.
     *
     * @param ticketId ticket whose status changes.
     * @param status   new status.
     * @param adminId  employee of the administrator who makes the change.
     * @return the updated ticket.
     * @throws BusinessException if the ticket does not exist, is closed, already
     *                           has that status, or has nobody assigned and the
     *                           new status needs somebody.
     */
    Ticket changeTicketStatus(long ticketId, TicketStatus status, long adminId) throws BusinessException;
    
}