package ips103.app.domain.entity;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;

import ips103.app.domain.validation.ValidationResult;
import ips103.app.domain.value.BookingKind;
import ips103.app.domain.value.BookingStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

/**
 * Domain entity of a booking of a facility: when, for whom, and who attends. When is
 * one or more slots of the same day, each one time booked without a break; the
 * booking starts when its first slot does.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Booking {
    /** Fewest attendees of a group booking, the member who books included. */
    public static final int GROUP_MINIMUM = 2;

    private long id;
    private int version;
    private long facilityId;
    /** Member who made the booking and may change it. */
    private long bookerId;
    @NonNull
    private BookingKind kind = BookingKind.INDIVIDUAL;
    @NonNull
    private BookingStatus status = BookingStatus.ACTIVE;
    /** When the booking was made. */
    @NonNull
    private LocalDateTime createdAt;
    /** When the booking last changed: made, cancelled or with other attendees. */
    @NonNull
    private LocalDateTime updatedAt;
    @NonNull
    private List<BookingAttendee> attendees = new ArrayList<>();
    /** The slots of the booking, in no particular order. */
    @NonNull
    private List<BookingSlot> slots = new ArrayList<>();

    /** @return the slots in the order of the day, the first one first. */
    public List<BookingSlot> orderedSlots() {
        return slots.stream().sorted(Comparator.comparing(BookingSlot::getStart)).toList();
    }

    /**
     * Returns when the booking starts: when its first slot does. It is what the gap
     * of 24 hours between two bookings of a member is measured from.
     *
     * @return the start of the first slot.
     */
    public LocalDateTime getStart() {
        assert !slots.isEmpty() : "a booking without slots has no start";
        return orderedSlots().get(0).getStart();
    }

    /**
     * Returns when the booking ends: when its last slot does.
     *
     * @return the end of the last slot.
     */
    public LocalDateTime getEnd() {
        assert !slots.isEmpty() : "a booking without slots has no end";
        return orderedSlots().get(slots.size() - 1).getEnd();
    }

    /** @return the members who attend, the one who books included. */
    public List<Long> attendeeIds() {
        return attendees.stream().map(BookingAttendee::getMemberId).toList();
    }

    /** @return whether the booking still holds its space. */
    public boolean isActive() {
        return status == BookingStatus.ACTIVE;
    }

    /**
     * Returns whether the booking has taken place, or is taking place: it started at
     * or before a moment. Such a booking counts as done and can no longer change.
     *
     * @param now the moment to compare with.
     * @return {@code true} if it started by then.
     */
    public boolean hasStarted(LocalDateTime now) {
        assert now != null : "the moment cannot be null";
        return !now.isBefore(getStart());
    }

    /**
     * Returns whether one of the slots of the booking shares some time with a range:
     * the hours between two slots are not the booking's.
     *
     * @param from start of the range.
     * @param to   end of the range.
     * @return {@code true} if a slot overlaps it; touching ends do not.
     */
    public boolean overlaps(LocalDateTime from, LocalDateTime to) {
        assert from != null && to != null : "the range cannot be null";
        return slots.stream().anyMatch(slot -> slot.overlaps(from, to));
    }

    /**
     * Validates what any booking needs: a facility, a booker, at least one slot, and
     * attendees that fit its kind: an individual booking is for the member who books
     * alone, and a group booking lists at least two different members, the one who
     * books among them.
     *
     * @return the broken rules, empty if the booking is valid.
     */
    public ValidationResult validate() {
        ValidationResult result = ValidationResult.valid();
        if (facilityId <= 0)
            result.add("facilityId", "booking.facility.required");
        if (bookerId <= 0)
            result.add("bookerId", "booking.booker.required");
        if (slots.isEmpty())
            return result.add("slots", "booking.time.required");
        result.addAll(validateAttendees(attendeeIds()));
        return result;
    }

    /**
     * Validates a list of attendees for this booking.
     *
     * @param memberIds the members who would attend.
     * @return the broken rules, empty if the list fits the kind of booking.
     */
    public ValidationResult validateAttendees(List<Long> memberIds) {
        assert memberIds != null : "the attendees cannot be null";
        ValidationResult result = ValidationResult.valid();
        if (new HashSet<>(memberIds).size() != memberIds.size())
            result.add("attendees", "booking.attendees.repeated");
        if (!memberIds.contains(bookerId))
            result.add("attendees", "booking.attendees.withoutBooker");
        if (kind == BookingKind.INDIVIDUAL && memberIds.size() != 1)
            result.add("attendees", "booking.attendees.individual");
        if (kind == BookingKind.GROUP && memberIds.size() < GROUP_MINIMUM)
            result.add("attendees", "booking.attendees.group");
        return result;
    }
}
