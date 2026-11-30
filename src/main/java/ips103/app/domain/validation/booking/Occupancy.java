package ips103.app.domain.validation.booking;

import ips103.app.domain.entity.Facility;

/**
 * How many members a booking of a facility would take there.
 *
 * @param facility  the facility.
 * @param attendees how many members attend, the booker included.
 */
public record Occupancy(Facility facility, int attendees) {

    /** Checks that the facility is there. */
    public Occupancy {
        assert facility != null : "the facility cannot be null";
    }
}
