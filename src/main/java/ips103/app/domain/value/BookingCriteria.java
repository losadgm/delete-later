package ips103.app.domain.value;

import java.time.LocalDateTime;
import java.util.Optional;

import ips103.app.domain.entity.Booking;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * How to filter and sort the bookings of a member: by kind, by state, and by the
 * date of the booking, when it was made or when it last changed.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class BookingCriteria {

    /** What the bookings can be sorted by. */
    public enum SortableColumns {
        /** When the booking starts. */
        START,
        /** When it was made. */
        CREATED,
        /** When it last changed. */
        UPDATED
    }

    /** The state of a booking to filter by; ANY means no filter. */
    public enum State {
        /** Every booking. */
        ANY,
        /** Active and not started yet. */
        ACTIVE,
        /** Active and started: it took place. */
        DONE,
        /** Cancelled. */
        CANCELLED
    }

    /** Kind of booking to filter by; empty means any kind. */
    private Optional<BookingKind> kind = Optional.empty();
    /** State of the booking to filter by; any by default. */
    private State state = State.ANY;
    /** What to sort by; the date of the booking by default. */
    private SortableColumns sort = SortableColumns.START;
    /** Whether the sort is ascending; descending by default, the latest first. */
    private boolean ascending;

    /**
     * Tells whether a booking passes the filter: its kind, and its state at a moment.
     *
     * @param booking the booking.
     * @param now     current date and time, which tells the bookings that are done.
     * @return {@code true} if the list filtered by this criteria shows it.
     */
    public boolean matches(Booking booking, LocalDateTime now) {
        assert booking != null && now != null : "the booking and the time cannot be null";
        boolean kindMatches = kind.map(wanted -> wanted == booking.getKind()).orElse(true);
        boolean stateMatches = switch (state) {
            case ANY -> true;
            case ACTIVE -> booking.isActive() && !booking.hasStarted(now);
            case DONE -> booking.isActive() && booking.hasStarted(now);
            case CANCELLED -> !booking.isActive();
        };
        return kindMatches && stateMatches;
    }

    /**
     * Returns the same sort without any filter, to find a booking the filter hides.
     *
     * @return a criteria with every kind and every state, sorted the same way.
     */
    public BookingCriteria withoutFilters() {
        return new BookingCriteria(Optional.empty(), State.ANY, sort, ascending);
    }
}
