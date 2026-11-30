package ips103.app.domain.validation.booking;

import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Booking;
import ips103.app.domain.value.BookingKind;

/**
 * What the rules of the room in a facility look at for one slot of a booking: the
 * kind of booking, the capacity of the facility and the other bookings that share
 * some of its time.
 *
 * @param index    position of the slot in the booking, the first one first, to
 *                 point at it.
 * @param slot     the time of the slot, one or more whole hours.
 * @param kind     individual or group: a group needs the facility to itself, an
 *                 individual booking only a place in it.
 * @param capacity how many members the facility holds, empty when the club does
 *                 not limit it.
 * @param others   the other active bookings of the facility that share some of
 *                 its time.
 */
public record SlotUse(int index, Stretch slot, BookingKind kind, Optional<Integer> capacity, List<Booking> others) {

    /** Copies the bookings and checks that nothing is missing. */
    public SlotUse {
        assert slot != null && kind != null && capacity != null : "the slot is whole";
        others = List.copyOf(others);
    }

    /** @return the property a rule broken in this slot points at. */
    public String property() {
        return "slots[" + index + "]";
    }

    /** @return whether a group booking holds the facility during the slot. */
    public boolean heldByAGroup() {
        return others.stream().anyMatch(other -> other.getKind() == BookingKind.GROUP);
    }

    /**
     * Returns how many places individual bookings take during the slot: in its
     * busiest hour, each booking a place. Two bookings of different hours of a long
     * slot take one place each hour, not two.
     *
     * @return the places taken in the busiest hour of the slot.
     */
    public long placesTaken() {
        return BookingPolicy.hoursOf(slot).stream()
                .mapToLong(hour -> others.stream().filter(other -> other.getKind() == BookingKind.INDIVIDUAL)
                        .filter(other -> other.overlaps(hour, hour.plus(BookingPolicy.HOUR))).count())
                .max().orElse(0);
    }
}
