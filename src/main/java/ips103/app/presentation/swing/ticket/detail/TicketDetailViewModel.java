package ips103.app.presentation.swing.ticket.detail;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import ips103.app.domain.entity.Ticket;
import ips103.app.domain.entity.TicketComment;
import ips103.app.domain.entity.TicketHistoryEntry;
import ips103.app.domain.value.TicketStatus;

/**
 * State of the detail of a ticket: the ticket, its conversation, its history,
 * who is looking at it and the names needed to show them. It also decides what
 * that person can do, so the window only shows what is possible.
 */
public final class TicketDetailViewModel {
    private final List<Runnable> listeners = new ArrayList<>();
    private Ticket ticket;
    private long viewerId;
    private boolean viewerReported;
    private List<TicketComment> comments = List.of();
    private List<TicketHistoryEntry> history = List.of();
    private Map<Long, String> facilityNames = Map.of();
    private Map<Long, String> employeeNames = Map.of();

    /**
     * Sets who is looking at the ticket and the names needed to show it.
     *
     * @param viewerId       employee of the session.
     * @param viewerReported whether that employee opened or reported the ticket.
     * @param facilityNames  names of the facilities, by id.
     * @param employeeNames  names of the employees, by id.
     */
    public void setContext(long viewerId, boolean viewerReported, Map<Long, String> facilityNames,
            Map<Long, String> employeeNames) {
        assert facilityNames != null : "facility names cannot be null";
        assert employeeNames != null : "employee names cannot be null";

        this.viewerId = viewerId;
        this.viewerReported = viewerReported;
        this.facilityNames = Map.copyOf(facilityNames);
        this.employeeNames = Map.copyOf(employeeNames);
    }

    /**
     * Replaces the ticket, its conversation and its history, and notifies the
     * listeners.
     *
     * @param ticket   ticket shown.
     * @param comments its comments, oldest first.
     * @param history  its history, oldest first.
     */
    public void setTicket(Ticket ticket, List<TicketComment> comments, List<TicketHistoryEntry> history) {
        assert ticket != null : "ticket cannot be null";
        assert comments != null : "comments cannot be null";
        assert history != null : "history cannot be null";

        this.ticket = ticket;
        this.comments = List.copyOf(comments);
        this.history = List.copyOf(history);
        listeners.forEach(Runnable::run);
    }

    /** @return the ticket shown. */
    public Ticket ticket() {
        return ticket;
    }

    /** @return its comments, oldest first. */
    public List<TicketComment> comments() {
        return comments;
    }

    /** @return its history, oldest first. */
    public List<TicketHistoryEntry> history() {
        return history;
    }

    /** @return the employee looking at the ticket. */
    public long viewerId() {
        return viewerId;
    }

    /** @return {@code true} if the viewer is the employee the ticket is assigned to. */
    public boolean viewerIsAssignee() {
        return ticket != null && ticket.getAssigneeId() != null && ticket.getAssigneeId() == viewerId;
    }

    /** @return {@code true} if the viewer opened the ticket or reported it as a duplicate. */
    public boolean viewerIsAuthor() {
        return ticket != null && (ticket.getAuthorId() == viewerId || viewerReported);
    }

    /** @return {@code true} if the viewer can write in the conversation now. */
    public boolean canReply() {
        return viewerIsAuthor() && ticket.getStatus() != TicketStatus.CLOSED;
    }

    /** @return {@code true} if the viewer can ask for details or close the ticket now. */
    public boolean canAct() {
        return viewerIsAssignee() && ticket.getStatus() == TicketStatus.ASSIGNED;
    }

    /** @return {@code true} if the assignee is waiting for the viewer to answer. */
    public boolean waitingForViewer() {
        return viewerIsAuthor() && ticket.getStatus() == TicketStatus.PENDING_RESPONSE;
    }

    /**
     * @param facilityId id of a facility.
     * @return its name, or its id if the name is not known.
     */
    public String facilityName(long facilityId) {
        return facilityNames.getOrDefault(facilityId, "#" + facilityId);
    }

    /**
     * @param employeeId id of an employee.
     * @return the full name, or the id if the name is not known.
     */
    public String employeeName(long employeeId) {
        return employeeNames.getOrDefault(employeeId, "#" + employeeId);
    }

    /** Runs the given action every time the ticket changes. */
    public void addListener(Runnable listener) {
        assert listener != null : "listener cannot be null";
        listeners.add(listener);
    }
}