package ips103.app.presentation.swing.ticket.admin;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import ips103.app.domain.entity.Ticket;
import ips103.app.presentation.swing.core.ObservableViewModel;

/**
 * State of the window of the latest tickets of the administrator: the tickets,
 * whether there are more to load, the names needed to show them and the result
 * of the last load.
 */
public final class LatestTicketsViewModel extends ObservableViewModel {
    private List<Ticket> tickets = List.of();
    private boolean hasMore;
    private Map<Long, String> facilityNames = Map.of();
    private Map<Long, String> employeeNames = Map.of();
    private Optional<String> error = Optional.empty();
    private LocalDateTime refreshedAt;

    /**
     * Replaces the data of the window and notifies the listeners.
     *
     * @param tickets       latest unclosed tickets, newest first.
     * @param hasMore       whether there are more unclosed tickets to load.
     * @param facilityNames names of the facilities, by id.
     * @param employeeNames names of the active employees, by id.
     * @param error         error of the load, if any.
     * @param refreshedAt   moment of the load.
     */
    public void setResult(List<Ticket> tickets, boolean hasMore, Map<Long, String> facilityNames,
            Map<Long, String> employeeNames, Optional<String> error, LocalDateTime refreshedAt) {
        assert tickets != null : "tickets cannot be null";
        assert facilityNames != null : "facility names cannot be null";
        assert employeeNames != null : "employee names cannot be null";

        this.tickets = List.copyOf(tickets);
        this.hasMore = hasMore;
        this.facilityNames = Map.copyOf(facilityNames);
        this.employeeNames = Map.copyOf(employeeNames);
        this.error = error == null ? Optional.empty() : error;
        this.refreshedAt = refreshedAt;
        notifyListeners();
    }

    /** @return the tickets shown, newest first. */
    public List<Ticket> tickets() {
        return tickets;
    }

    /** @return {@code true} if there are more unclosed tickets to load. */
    public boolean hasMore() {
        return hasMore;
    }

    /** @return the error of the last load, if any. */
    public Optional<String> error() {
        return error;
    }

    /** @return the moment of the last load, {@code null} before the first one. */
    public LocalDateTime refreshedAt() {
        return refreshedAt;
    }

    /** @return the names of the active employees by id, to choose a new assignee. */
    public Map<Long, String> employeeNames() {
        return employeeNames;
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
}