package ips103.app.domain.validation.booking;

import java.time.LocalDateTime;

import ips103.app.domain.entity.Booking;

/**
 * What the rules of changing a booking look at: the booking as it is, who wants to
 * change it, the version they read and the current time.
 *
 * @param booking  the booking as it is stored.
 * @param memberId the member who wants to change it.
 * @param version  the version of the booking they read.
 * @param now      current date and time.
 */
public record ChangeFacts(Booking booking, long memberId, int version, LocalDateTime now) {

    /** Checks that nothing is missing. */
    public ChangeFacts {
        assert booking != null && now != null : "the booking and the time are needed";
    }
}
