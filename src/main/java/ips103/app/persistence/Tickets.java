package ips103.app.persistence;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Ticket;
import ips103.app.domain.entity.TicketComment;
import ips103.app.domain.entity.TicketHistoryEntry;
import ips103.app.domain.value.TicketType;

public interface Tickets {

    /**
     * Saves a new ticket.
     *
     * @param ticket ticket to save; the assigned id and version are set on it.
     * @return the saved ticket.
     */
    Ticket save(Ticket ticket);

    /**
     * Returns the ticket with the given id.
     *
     * @param id ticket id.
     * @return the ticket, or {@code Optional.empty()} if there is none with that
     *         id.
     */
    Optional<Ticket> findById(long id);

    /**
     * Returns the open ticket (not closed) of the same facility, type and day, if
     * there is one.
     *
     * @param facilityId facility of the ticket.
     * @param type       type of the ticket.
     * @param openedOn   day the ticket was opened.
     * @return the duplicate, or {@code Optional.empty()} if there is none.
     */
    Optional<Ticket> findOpenDuplicate(long facilityId, TicketType type, LocalDate openedOn);

    /**
     * Adds an employee as reporter of a ticket (for whoever reported a merged
     * duplicate; the author counts implicitly).
     *
     * @param ticketId   ticket to report.
     * @param employeeId employee that reports it.
     */
    void addReporter(long ticketId, long employeeId);

    /**
     * Checks whether an employee is already a reporter of a ticket.
     *
     * @param ticketId   ticket to check.
     * @param employeeId employee to check.
     * @return {@code true} if the employee already reported the ticket.
     */
    boolean isReporter(long ticketId, long employeeId);

    /**
     * Adds a comment to a ticket.
     *
     * @param comment comment to save; the assigned id is set on it.
     * @return the saved comment.
     */
    TicketComment addComment(TicketComment comment);

    /**
     * Adds an entry to the audit trail of a ticket.
     *
     * @param entry entry to save; the assigned id is set on it.
     * @return the saved entry.
     */
    TicketHistoryEntry addHistoryEntry(TicketHistoryEntry entry);

    /**
     * Counts the tickets assigned to an employee that are not closed yet.
     *
     * @param employeeId employee to check.
     * @return the number of unclosed tickets assigned to the employee.
     */
    int countUnclosedAssignedTo(long employeeId);

    /**
     * Lists the tickets that are not closed yet, of every facility.
     *
     * @return the tickets, by facility and oldest first, empty if there are none.
     */
    List<Ticket> findUnclosed();

    /**
     * Lists the most recently created tickets that are not closed yet, of every
     * facility.
     *
     * @param limit how many tickets to return at most.
     * @return the tickets, newest first, empty if there are none.
     */
    List<Ticket> findLatestUnclosed(int limit);

    /**
     * Returns the tickets opened within some days.
     *
     * @param from first day, included.
     * @param to   last day, included.
     * @return the tickets, oldest first.
     */
    List<Ticket> findOpenedBetween(LocalDate from, LocalDate to);

    /**
     * Counts the tickets closed within some days.
     *
     * @param from first day, included.
     * @param to   last day, included.
     * @return how many tickets were closed.
     */
    int countClosedBetween(LocalDate from, LocalDate to);

    /**
     * Counts the tickets that were waiting to be resolved at a moment: opened before
     * it and not closed until it.
     *
     * @param at the moment.
     * @return how many tickets were unresolved then.
     */
    int countUnresolvedAt(LocalDateTime at);

    /**
     * Lists the tickets assigned to an employee, newest first.
     *
     * @param employeeId employee to check.
     * @return the tickets, empty if there are none.
     */
    List<Ticket> findByAssignee(long employeeId);

    /**
     * Updates the status and assignee of a ticket; fails if it changed since it
     * was read, so that change is not lost.
     *
     * @param ticket ticket with the data to save (identified by id and version);
     *               its version is increased.
     * @return the updated ticket.
     */
    Ticket update(Ticket ticket);

    /**
     * Lists the tickets an employee created or reported as a duplicate, newest
     * first.
     *
     * @param employeeId employee to check.
     * @return the tickets, empty if there are none.
     */
    List<Ticket> findByAuthorOrReporter(long employeeId);

    /**
     * Lists the comments of a ticket, oldest first.
     *
     * @param ticketId ticket to check.
     * @return the comments, empty if there are none.
     */
    List<TicketComment> findComments(long ticketId);
    /**
     * Lists the audit trail of a ticket, oldest first.
     *
     * @param ticketId ticket to check.
     * @return the entries of its history, empty if there are none.
     */
    List<TicketHistoryEntry> findHistory(long ticketId);

    /**
     * Finds the comments an employee wrote on any ticket.
     *
     * @param employeeId id of the employee.
     * @return the comments, the latest first, empty if there are none.
     */
    List<TicketComment> findCommentsBy(long employeeId);

    /**
     * Finds the changes an employee made to any ticket.
     *
     * @param employeeId id of the employee.
     * @return the entries of the audit trail, the latest first, empty if there are none.
     */
    List<TicketHistoryEntry> findHistoryBy(long employeeId);
}
