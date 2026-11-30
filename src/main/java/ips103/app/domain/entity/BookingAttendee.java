package ips103.app.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A member who attends a booking, and the pass their use came from, so it can be
 * given back.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class BookingAttendee {
    private long id;
    private int version;
    private long bookingId;
    private long memberId;
    private long passId;
}
