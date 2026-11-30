package ips103.app.presentation.swing.booking;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.validation.booking.BookingPolicy;
import ips103.app.domain.validation.booking.Stretch;
import ips103.app.service.booking.BookingService.FacilityDay;

/**
 * What is chosen on the timeline: a facility, a day and the slots of a booking, the
 * first one first.
 *
 * <p>The slots are kept as they come. The form may write one that does not start
 * on the hour, or two that touch, and the timeline draws it as it is, in red when
 * the rules refuse it. The gestures of the timeline are what snap: a click takes an
 * hour or takes it away, a drag draws whole hours, and a grip or a move snaps the
 * slot it touches to the nearest hours. Any hour of the day can be chosen, so a
 * full one is taken too, and shows in red. They never take more hours than a
 * booking may: once it has them all, a click starts the choice again.
 *
 * @param facilityId the facility.
 * @param day        the day.
 * @param slots      the slots, in order.
 */
record HourSelection(long facilityId, LocalDate day, List<Stretch> slots) {
    private static final Duration HOUR = BookingPolicy.HOUR;
    private static final long MOST_MINUTES = HOUR.toMinutes() * BookingPolicy.MAXIMUM_HOURS;

    /** Sorts the slots and checks that they are of the day. */
    HourSelection {
        assert day != null && slots != null : "the selection is whole";
        slots = slots.stream().sorted(Comparator.comparing(Stretch::start)).toList();
        assert slots.stream().allMatch(slot -> slot.start().toLocalDate().equals(day)) : "every slot is of its day";
    }

    /**
     * @param day the day of a facility.
     * @return whether the slots are of that facility and that day.
     */
    boolean isOn(FacilityDay day) {
        return facilityId == day.facility().getId() && this.day.equals(day.day());
    }

    /**
     * @param current what is chosen, if anything.
     * @param day     the day of a facility.
     * @return the slots chosen on that lane, none when the choice is of another.
     */
    static List<Stretch> slotsOn(Optional<HourSelection> current, FacilityDay day) {
        return current.filter(chosen -> chosen.isOn(day)).map(HourSelection::slots).orElse(List.of());
    }

    /**
     * What a click on an hour does. On a chosen one it takes that hour away from its
     * slot. On another it adds it, or starts the choice again with it when the
     * booking has no hours left or the click is on another lane.
     *
     * @param current what is chosen now.
     * @param day     the day of the lane clicked.
     * @param hour    when the hour clicked starts.
     * @return what is chosen after the click, empty when nothing is left.
     */
    static Optional<HourSelection> toggle(Optional<HourSelection> current, FacilityDay day, LocalDateTime hour) {
        List<Stretch> lane = slotsOn(current, day);
        Stretch clicked = new Stretch(hour, hour.plus(HOUR));
        if (lane.stream().anyMatch(slot -> slot.covers(hour)))
            return of(day, lane.stream().flatMap(slot -> without(slot, clicked).stream()).toList());
        Optional<HourSelection> added = place(day, lane, clicked);
        return added.isPresent() ? added : place(day, List.of(), clicked);
    }

    /**
     * Adds a slot to others of a lane, if the booking can take it: it falls within
     * the day, it does not overlap them, and all of them together take no more hours
     * than a booking may. Slots that touch it join it.
     *
     * @param day    the day of the lane.
     * @param others the other slots chosen there.
     * @param slot   the slot to add.
     * @return what is chosen with it, or empty when it cannot be added.
     */
    static Optional<HourSelection> place(FacilityDay day, List<Stretch> others, Stretch slot) {
        boolean inTheDay = !slot.start().isBefore(day.opens()) && !slot.end().isAfter(day.closes());
        boolean overlaps = others.stream().anyMatch(other -> other.start().isBefore(slot.end())
                && slot.start().isBefore(other.end()));
        if (!inTheDay || overlaps || minutesOf(others) + minutes(slot) > MOST_MINUTES)
            return Optional.empty();
        List<Stretch> all = new ArrayList<>(others);
        all.add(slot);
        return Optional.of(new HourSelection(day.facility().getId(), day.day(), joined(all)));
    }

    /**
     * The slot a drag draws: the hour pressed, and as many whole hours as the pointer
     * has crossed towards the side it goes, or as many as the booking has left.
     *
     * @param day    the day of the lane.
     * @param others the other slots chosen there.
     * @param anchor when the hour pressed starts.
     * @param at     where the pointer is now.
     * @return what is chosen with it, or empty when not even the hour pressed fits.
     */
    static Optional<HourSelection> draw(FacilityDay day, List<Stretch> others, LocalDateTime anchor,
            LocalDateTime at) {
        boolean forward = !at.isBefore(anchor.plus(HOUR));
        int wanted = forward ? hoursBetween(anchor, ceilHour(at))
                : at.isBefore(anchor) ? hoursBetween(floorHour(at), anchor) + 1 : 1;
        for (int hours = wanted; hours >= 1; hours--) {
            LocalDateTime start = forward ? anchor : anchor.minus(HOUR.multipliedBy(hours - 1L));
            Optional<HourSelection> placed = place(day, others, new Stretch(start, start.plus(HOUR.multipliedBy(hours))));
            if (placed.isPresent())
                return placed;
        }
        return Optional.empty();
    }

    /**
     * Pulls the start of a slot to the hour nearest the pointer. The end snaps to its
     * nearest hour too and stays; when the booking cannot take that many hours, the
     * start stops where it still can.
     *
     * @param day    the day of the lane.
     * @param others the other slots chosen there.
     * @param slot   the slot pulled, as it was when grabbed.
     * @param at     where the start is pulled to.
     * @return what is chosen after the pull, or empty when nothing fits.
     */
    static Optional<HourSelection> pullStart(FacilityDay day, List<Stretch> others, Stretch slot, LocalDateTime at) {
        LocalDateTime end = nearestHour(slot.end());
        for (int hours = Math.max(hoursBetween(nearestHour(at), end), 1); hours >= 1; hours--) {
            Optional<HourSelection> placed = place(day, others, new Stretch(end.minus(HOUR.multipliedBy(hours)), end));
            if (placed.isPresent())
                return placed;
        }
        return Optional.empty();
    }

    /**
     * Pulls the end of a slot to the hour nearest the pointer, as
     * {@link #pullStart} does with its start.
     *
     * @param day    the day of the lane.
     * @param others the other slots chosen there.
     * @param slot   the slot pulled, as it was when grabbed.
     * @param at     where the end is pulled to.
     * @return what is chosen after the pull, or empty when nothing fits.
     */
    static Optional<HourSelection> pullEnd(FacilityDay day, List<Stretch> others, Stretch slot, LocalDateTime at) {
        LocalDateTime start = nearestHour(slot.start());
        for (int hours = Math.max(hoursBetween(start, nearestHour(at)), 1); hours >= 1; hours--) {
            Optional<HourSelection> placed = place(day, others, new Stretch(start, start.plus(HOUR.multipliedBy(hours))));
            if (placed.isPresent())
                return placed;
        }
        return Optional.empty();
    }

    /**
     * Moves a slot so it starts at the hour nearest a moment, its length rounded to
     * whole hours.
     *
     * @param day    the day of the lane.
     * @param others the other slots chosen there.
     * @param slot   the slot moved, as it was when grabbed.
     * @param start  where the pointer wants it to start.
     * @return what is chosen after the move, or empty when it does not fit there.
     */
    static Optional<HourSelection> move(FacilityDay day, List<Stretch> others, Stretch slot, LocalDateTime start) {
        long hours = Math.max(Math.round(minutes(slot) / (double) HOUR.toMinutes()), 1);
        LocalDateTime from = nearestHour(start);
        return place(day, others, new Stretch(from, from.plus(HOUR.multipliedBy(hours))));
    }

    /**
     * @param at a moment.
     * @return the start of the hour it falls in.
     */
    static LocalDateTime floorHour(LocalDateTime at) {
        return at.truncatedTo(ChronoUnit.HOURS);
    }

    private static Optional<HourSelection> of(FacilityDay day, List<Stretch> slots) {
        return slots.isEmpty() ? Optional.empty()
                : Optional.of(new HourSelection(day.facility().getId(), day.day(), slots));
    }

    /** What is left of a slot once an hour is taken out of it: none, one or two pieces. */
    private static List<Stretch> without(Stretch slot, Stretch hour) {
        List<Stretch> left = new ArrayList<>();
        if (slot.start().isBefore(hour.start()))
            left.add(new Stretch(slot.start(), min(slot.end(), hour.start())));
        if (slot.end().isAfter(hour.end()))
            left.add(new Stretch(max(slot.start(), hour.end()), slot.end()));
        return left;
    }

    /** The slots with the ones that touch joined into one. */
    private static List<Stretch> joined(List<Stretch> slots) {
        List<Stretch> joined = new ArrayList<>();
        for (Stretch slot : slots.stream().sorted(Comparator.comparing(Stretch::start)).toList()) {
            int last = joined.size() - 1;
            if (last >= 0 && joined.get(last).end().equals(slot.start()))
                joined.set(last, new Stretch(joined.get(last).start(), slot.end()));
            else
                joined.add(slot);
        }
        return joined;
    }

    private static long minutes(Stretch slot) {
        return Duration.between(slot.start(), slot.end()).toMinutes();
    }

    private static long minutesOf(List<Stretch> slots) {
        return slots.stream().mapToLong(HourSelection::minutes).sum();
    }

    private static LocalDateTime ceilHour(LocalDateTime at) {
        LocalDateTime floor = floorHour(at);
        return floor.equals(at) ? floor : floor.plus(HOUR);
    }

    /** The hour nearest a moment, the later one at the half. */
    private static LocalDateTime nearestHour(LocalDateTime at) {
        LocalDateTime floor = floorHour(at);
        return Duration.between(floor, at).toMinutes() * 2 >= HOUR.toMinutes() ? floor.plus(HOUR) : floor;
    }

    private static int hoursBetween(LocalDateTime from, LocalDateTime to) {
        return (int) Math.max(Duration.between(from, to).toMinutes() / HOUR.toMinutes(), 0);
    }

    private static LocalDateTime min(LocalDateTime one, LocalDateTime other) {
        return one.isBefore(other) ? one : other;
    }

    private static LocalDateTime max(LocalDateTime one, LocalDateTime other) {
        return one.isAfter(other) ? one : other;
    }
}
