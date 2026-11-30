package ips103.app.domain.validation.booking;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Booking;
import ips103.app.domain.entity.Member;

/**
 * What the rules of an attendee look at: who they are, whether they can pay, their
 * other bookings near the one they would attend and whether others may add them.
 *
 * @param index         their position in the list of attendees, to point at them.
 * @param memberId      id of the member.
 * @param member        the member, empty when there is no such member.
 * @param hasUses       whether a matching facility pass can pay, or this existing attendance already paid.
 * @param theirBookings their active bookings near the one they would attend.
 * @param start         when the booking they would attend starts.
 * @param bookingId     id of that booking, 0 while it is not made, so it is not
 *                      taken for one of their other bookings.
 * @param findable      whether other members may find them and add them;
 *                      {@code false} once they object.
 */
public record AttendeeFacts(int index, long memberId, Optional<Member> member, boolean hasUses,
        List<Booking> theirBookings, LocalDateTime start, long bookingId, boolean findable) {

    /** Copies the bookings and checks that nothing is missing. */
    public AttendeeFacts {
        assert member != null && start != null : "the attendee and the start are needed";
        theirBookings = List.copyOf(theirBookings);
    }

    /**
     * The same attendee for a booking that would start at another time, as the
     * calendar asks hour by hour without reading their bookings again.
     *
     * @param otherStart when that booking would start.
     * @return the facts of the attendee for it.
     */
    public AttendeeFacts at(LocalDateTime otherStart) {
        return new AttendeeFacts(index, memberId, member, hasUses, theirBookings, otherStart, bookingId, findable);
    }

    /** @return the property a rule broken by this attendee points at. */
    public String property() {
        return "attendees[" + index + "]";
    }
}
