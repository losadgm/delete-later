package ips103.app.domain.value;

/**
 * State of a booking.
 */
public enum BookingStatus {
    /** The space is held for its attendees. */
    ACTIVE,
    /** The booking was cancelled and its uses returned. */
    CANCELLED
}
