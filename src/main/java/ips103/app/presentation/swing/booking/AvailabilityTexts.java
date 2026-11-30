package ips103.app.presentation.swing.booking;

import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.booking.BookingService.FacilityDay;
import ips103.app.service.booking.BookingService.HourSlot;
import ips103.app.service.booking.BookingService.Reason;

/**
 * How the bookings window reads an hour of a facility: free, shared, taken, or
 * why it cannot be booked. The map and the window tell an hour the same way, so
 * both ask this class instead of keeping a copy of the conditions.
 */
final class AvailabilityTexts {

    /** What an hour of a facility looks like to the member. */
    enum Look {
        /** Free, nobody there. */
        FREE("booking.timeline.legend.free"),
        /** Free for an individual booking, with some places already taken. */
        SHARED("booking.timeline.legend.shared"),
        /** A group has the facility to itself. */
        GROUP("booking.timeline.legend.taken"),
        /** Individual bookings are there, so a group cannot have it. */
        IN_USE("booking.timeline.legend.taken"),
        /** No place is left for an individual booking. */
        FULL("booking.timeline.legend.taken"),
        /** The member attends a booking then. */
        YOURS("booking.timeline.legend.yours"),
        /** Less than 24 hours from another booking of an attendee. */
        TOO_CLOSE("booking.timeline.legend.tooClose"),
        /** Too close to be the first hour, but it may come after one before it. */
        ONLY_LATER("booking.timeline.legend.onlyLater"),
        /** No work team looks after the facility. */
        UNSTAFFED("booking.timeline.legend.unstaffed"),
        /** Gone, or not available for another reason. */
        UNAVAILABLE("booking.timeline.legend.past");

        private final String key;

        Look(String key) {
            this.key = key;
        }

        /** @return the text of this look in the language in use. */
        String text() {
            return Messages.text(key);
        }
    }

    private AvailabilityTexts() {
    }

    /**
     * Returns what an hour of a facility looks like.
     *
     * @param day  the facility on its day.
     * @param hour the hour.
     * @return its look.
     */
    static Look lookOf(FacilityDay day, HourSlot hour) {
        assert day != null && hour != null : "the day and the hour cannot be null";
        if (has(hour.asFirst(), "booking.time.past"))
            return Look.UNAVAILABLE;
        if (has(day.dayReasons(), "booking.facility.unstaffed"))
            return Look.UNSTAFFED;
        if (hour.yours())
            return Look.YOURS;
        if (has(hour.afterFirst(), "booking.facility.taken"))
            return Look.GROUP;
        if (has(hour.afterFirst(), "booking.facility.inUse"))
            return Look.IN_USE;
        if (has(hour.afterFirst(), "booking.facility.full"))
            return Look.FULL;
        if (!hour.afterFirst().isEmpty() || !day.dayReasons().isEmpty())
            return Look.UNAVAILABLE;
        if (has(hour.asFirst(), "booking.attendee.tooClose"))
            return earlierFirst(day, hour) ? Look.ONLY_LATER : Look.TOO_CLOSE;
        if (!hour.asFirst().isEmpty())
            return Look.UNAVAILABLE;
        return hour.placesTaken() > 0 && day.facility().knownCapacity().isPresent() ? Look.SHARED : Look.FREE;
    }

    /**
     * Returns whether the member can start a booking at that hour.
     *
     * @param day  the facility on its day.
     * @param hour the hour.
     * @return {@code true} if the hour may be the first of a booking.
     */
    static boolean canStart(FacilityDay day, HourSlot hour) {
        Look look = lookOf(day, hour);
        return look == Look.FREE || look == Look.SHARED || look == Look.ONLY_LATER;
    }

    private static boolean has(java.util.List<Reason> reasons, String code) {
        return reasons.stream().anyMatch(reason -> reason.code().equals(code));
    }

    private static boolean earlierFirst(FacilityDay day, HourSlot hour) {
        for (HourSlot other : day.hours())
            if (other.start().isBefore(hour.start()) && other.asFirst().isEmpty())
                return true;
        return false;
    }
}
