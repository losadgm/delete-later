package ips103.app.domain.value;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.Booking;
import ips103.app.domain.entity.BookingSlot;

/**
 * Unit tests of the filter of the bookings of a member: by kind, and by state at a
 * moment.
 */
class BookingCriteriaTest {
    private static final LocalDateTime TEN = LocalDateTime.of(2026, 11, 10, 10, 0);

    @Test
    void filtersByKindAndByStateAtAMoment() {
        Booking group = booking(BookingKind.GROUP, BookingStatus.ACTIVE);

        assertTrue(new BookingCriteria().matches(group, TEN), "no filter lets every booking through");
        assertFalse(criteria(Optional.of(BookingKind.INDIVIDUAL), BookingCriteria.State.ANY).matches(group, TEN));
        assertTrue(criteria(Optional.empty(), BookingCriteria.State.ACTIVE).matches(group, TEN.minusMinutes(1)));
        assertTrue(criteria(Optional.empty(), BookingCriteria.State.DONE).matches(group, TEN),
                "a booking that starts now is done");
        assertTrue(criteria(Optional.empty(), BookingCriteria.State.CANCELLED)
                .matches(booking(BookingKind.GROUP, BookingStatus.CANCELLED), TEN));
    }

    @Test
    void dropsTheFiltersAndKeepsTheSort() {
        BookingCriteria filtered = new BookingCriteria(Optional.of(BookingKind.GROUP), BookingCriteria.State.DONE,
                BookingCriteria.SortableColumns.UPDATED, true);

        assertEquals(new BookingCriteria(Optional.empty(), BookingCriteria.State.ANY,
                BookingCriteria.SortableColumns.UPDATED, true), filtered.withoutFilters());
    }

    private static BookingCriteria criteria(Optional<BookingKind> kind, BookingCriteria.State state) {
        return new BookingCriteria(kind, state, BookingCriteria.SortableColumns.START, false);
    }

    private static Booking booking(BookingKind kind, BookingStatus status) {
        return new Booking(1, 1, 1, 1, kind, status, TEN.minusDays(1), TEN.minusDays(1), new ArrayList<>(),
                new ArrayList<>(List.of(new BookingSlot(1, 1, 1, TEN, TEN.plusHours(1)))));
    }
}
