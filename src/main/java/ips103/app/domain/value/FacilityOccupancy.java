package ips103.app.domain.value;

/** How busy a facility is in the hour under way. */
public enum FacilityOccupancy {
    /** Outside the opening hours. */
    CLOSED,
    /** Open and nobody has booked the hour. */
    FREE,
    /** Individual bookings share the hour and places are left. */
    SHARED,
    /** Individual bookings take every place of the hour. */
    FULL,
    /** A group has the facility to itself during the hour. */
    GROUP
}
