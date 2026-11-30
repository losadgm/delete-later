package ips103.app.presentation.swing.ticket.list;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import ips103.app.domain.entity.Ticket;
import ips103.app.domain.value.TicketStatus;

/**
 * State of the tickets window, the one window of the tickets of an employee:
 * the tickets they created or reported, the tickets assigned to them, the
 * filters in use and the names needed to show them.
 */
public final class TicketsViewModel {
    /** Orders the tickets by their last update, the most recent first. */
    private static final Comparator<Ticket> NEWEST_FIRST = Comparator
            .comparing(Ticket::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(Ticket::getId, Comparator.reverseOrder());

    /** The two lists of the window, one per tab. */
    public enum Tab {
        /** Tickets the employee created or reported as a duplicate. */
        CREATED,
        /** Tickets the employee has to solve. */
        ASSIGNED
    }

    private final List<Runnable> listeners = new ArrayList<>();
    private List<Ticket> created = List.of();
    private List<Ticket> assigned = List.of();
    private Map<Long, String> facilityNames = Map.of();
    private Map<Long, String> employeeNames = Map.of();
    private long employeeId;
    private Optional<String> error = Optional.empty();
    private LocalDateTime refreshedAt;
    private Tab tab = Tab.CREATED;
    private TicketStatus statusFilter;
    private long facilityFilter;
    private String textFilter = "";

    /**
     * Replaces the data of the window and notifies the listeners.
     *
     * @param employeeId    employee of the session (0 if there is none).
     * @param created       tickets the employee created or reported.
     * @param assigned      tickets assigned to the employee.
     * @param facilityNames names of the facilities, by id.
     * @param employeeNames names of the employees, by id.
     * @param error         error of the load, if any.
     * @param refreshedAt   moment of the load.
     */
    public void setResult(long employeeId, List<Ticket> created, List<Ticket> assigned,
            Map<Long, String> facilityNames, Map<Long, String> employeeNames, Optional<String> error,
            LocalDateTime refreshedAt) {
        assert created != null : "created cannot be null";
        assert assigned != null : "assigned cannot be null";
        assert facilityNames != null : "facility names cannot be null";
        assert employeeNames != null : "employee names cannot be null";

        this.employeeId = employeeId;
        this.created = created.stream().sorted(NEWEST_FIRST).toList();
        this.assigned = assigned.stream().sorted(NEWEST_FIRST).toList();
        this.facilityNames = Map.copyOf(facilityNames);
        this.employeeNames = Map.copyOf(employeeNames);
        this.error = error == null ? Optional.empty() : error;
        this.refreshedAt = refreshedAt;
        notifyListeners();
    }

    /**
     * Changes the filters and notifies the listeners.
     *
     * @param status   status to show, {@code null} for every status.
     * @param facility facility to show, 0 for every facility.
     * @param text     text to search in the reference or the description, blank
     *                 for any.
     */
    public void setFilters(TicketStatus status, long facility, String text) {
        this.statusFilter = status;
        this.facilityFilter = facility;
        this.textFilter = text == null ? "" : text.strip();
        notifyListeners();
    }

    /** @param tab list shown, which the filters and the count apply to. */
    public void setTab(Tab tab) {
        assert tab != null : "the tab cannot be null";
        this.tab = tab;
        notifyListeners();
    }

    /** @return the list shown. */
    public Tab tab() {
        return tab;
    }

    /**
     * @param list one of the two lists.
     * @return its tickets, newest first, without filtering.
     */
    public List<Ticket> all(Tab list) {
        return list == Tab.CREATED ? created : assigned;
    }

    /**
     * @param list one of the two lists.
     * @return its tickets that pass the filters, newest first.
     */
    public List<Ticket> visible(Tab list) {
        return all(list).stream().filter(this::passesFilters).toList();
    }

    /**
     * @return the tickets the employee created or reported that are waiting for
     *         them to answer a request for details.
     */
    public List<Ticket> waitingForMyReply() {
        return created.stream().filter(ticket -> ticket.getStatus() == TicketStatus.PENDING_RESPONSE).toList();
    }

    /**
     * @param ticket ticket of the window.
     * @return {@code true} if the employee opened or reported it, so they can
     *         reply on it.
     */
    public boolean isMine(Ticket ticket) {
        return created.stream().anyMatch(mine -> mine.getId() == ticket.getId());
    }

    /** @return the employee of the session, 0 if there is none. */
    public long employeeId() {
        return employeeId;
    }

    /** @return the name of the employee of the session, empty if there is none. */
    public String userName() {
        return employeeId <= 0 ? "" : employeeName(employeeId);
    }

    /** @return the error of the last load, if any. */
    public Optional<String> error() {
        return error;
    }

    /** @return the moment of the last load, {@code null} before the first one. */
    public LocalDateTime refreshedAt() {
        return refreshedAt;
    }

    /** @return the names of the facilities by id, to choose them in the filter. */
    public Map<Long, String> facilityNames() {
        return facilityNames;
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

    /** Runs the given action every time the state changes. */
    public void addListener(Runnable listener) {
        assert listener != null : "listener cannot be null";
        listeners.add(listener);
    }

    private boolean passesFilters(Ticket ticket) {
        if (statusFilter != null && ticket.getStatus() != statusFilter)
            return false;
        if (facilityFilter > 0 && ticket.getFacilityId() != facilityFilter)
            return false;
        if (textFilter.isEmpty())
            return true;
        String text = textFilter.toLowerCase(Locale.ROOT);
        String reference = "#" + ticket.getId();
        return reference.equals(text) || String.valueOf(ticket.getId()).equals(text)
                || ticket.getDescription().toLowerCase(Locale.ROOT).contains(text);
    }

    private void notifyListeners() {
        listeners.forEach(Runnable::run);
    }
}