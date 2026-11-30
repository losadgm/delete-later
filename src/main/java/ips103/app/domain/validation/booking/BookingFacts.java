package ips103.app.domain.validation.booking;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Booking;
import ips103.app.domain.entity.BookingSlot;
import ips103.app.domain.entity.Facility;

/**
 * What the rules of a booking look at, to make it or to change who attends it: the
 * booking as it would be, the current time, its facility, the other bookings that
 * hold the facility then, and the facts of each attendee to check.
 *
 * @param booking            the booking as it would be.
 * @param now                current date and time.
 * @param facility           the facility it books, empty when there is no such one.
 * @param sharingTheFacility active bookings of the facility around its slots; the
 *                           rules keep the ones that share a slot with it.
 * @param attendees          the facts of the attendees to check: all of them when
 *                           booking, the ones who join when changing attendees.
 */
public record BookingFacts(Booking booking, LocalDateTime now, Optional<Facility> facility,
        List<Booking> sharingTheFacility,
        List<AttendeeFacts> attendees) {

    /** Copies the lists and checks that nothing is missing. */
    public BookingFacts {
        assert booking != null && now != null && facility != null : "the booking, the time and the facility";
        sharingTheFacility = List.copyOf(sharingTheFacility);
        attendees = List.copyOf(attendees);
    }

    /** @return the hours of the booking, the first one first. */
    public List<Stretch> slots() {
        return booking.orderedSlots().stream().map(slot -> new Stretch(slot.getStart(), slot.getEnd())).toList();
    }

    /**
     * Each slot of the booking with what shares its hour in the facility: the other
     * active bookings that overlap it.
     *
     * @return the slots, the first one first.
     */
    public List<SlotUse> slotUses() {
        List<SlotUse> uses = new ArrayList<>();
        List<BookingSlot> ordered = booking.orderedSlots();
        Optional<Integer> capacity = facility.flatMap(Facility::knownCapacity);
        for (int index = 0; index < ordered.size(); index++) {
            BookingSlot slot = ordered.get(index);
            List<Booking> others = sharingTheFacility.stream()
                    .filter(other -> other.isActive() && other.getId() != booking.getId())
                    .filter(other -> other.overlaps(slot.getStart(), slot.getEnd())).toList();
            uses.add(new SlotUse(index, new Stretch(slot.getStart(), slot.getEnd()), booking.getKind(), capacity,
                    others));
        }
        return uses;
    }

    /** @return the attendees other than the member who books, whom the booker adds. */
    public List<AttendeeFacts> othersAttending() {
        return attendees.stream().filter(attendee -> attendee.memberId() != booking.getBookerId()).toList();
    }

    /**
     * How many members the booking would take to its facility. Asked once the
     * facility is known to exist.
     *
     * @return the occupancy of the facility.
     */
    public Occupancy occupancy() {
        return new Occupancy(facility.orElseThrow(), booking.getAttendees().size());
    }
}
