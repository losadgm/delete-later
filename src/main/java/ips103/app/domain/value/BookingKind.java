package ips103.app.domain.value;

/**
 * Who a booking is for: the member who books, alone, or a group of members.
 */
public enum BookingKind {
    /** One member, the one who books. No guests. */
    INDIVIDUAL,
    /** The member who books and the members they list. */
    GROUP
}
