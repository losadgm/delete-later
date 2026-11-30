package ips103.app.domain.entity;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

/**
 * A slot of a booking: a stretch of whole hours booked without a break. A booking
 * takes one or more of them on the same day, apart from each other.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class BookingSlot {
    private long id;
    private int version;
    private long bookingId;
    @NonNull
    private LocalDateTime start;
    @NonNull
    private LocalDateTime end;

    /**
     * Returns whether the slot and a time range share some time.
     *
     * @param from start of the range.
     * @param to   end of the range.
     * @return {@code true} if they overlap; touching ends do not.
     */
    public boolean overlaps(LocalDateTime from, LocalDateTime to) {
        assert from != null && to != null : "the range cannot be null";
        return start.isBefore(to) && end.isAfter(from);
    }
}
