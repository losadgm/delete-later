package ips103.app.domain.validation.booking;

import static ips103.app.domain.validation.rule.Rule.all;
import static ips103.app.domain.validation.rule.Rule.breaks;
import static ips103.app.domain.validation.rule.Rule.firstOf;
import static ips103.app.domain.validation.rule.Rule.forEach;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

import ips103.app.domain.entity.Booking;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.validation.ValidationResult;
import ips103.app.domain.validation.rule.Rule;
import ips103.app.domain.value.BookingKind;

/**
 * The rules of the bookings of the club, each condition written once and composed
 * for each operation: {@link #TO_BOOK}, {@link #TO_CHANGE} and
 * {@link #TO_CHANGE_ATTENDEES}. The calendar of availability asks the same rules
 * hour by hour ({@link #AN_HOUR_AS_THE_FIRST}, {@link #AN_HOUR_AFTER_THE_FIRST}), so
 * what it shows free is what can be booked.
 *
 * <p>A booking takes one or more slots on the same day. A slot is a stretch of
 * whole hours, starting and ending on the hour: time booked without a break is one
 * slot, and a break between two stretches makes them two, so two slots never touch.
 * All the slots together last no more than {@link #MAXIMUM_HOURS}. The booking
 * starts when its first slot does, and that is where the gap of 24 hours is
 * measured from. Nothing is booked further ahead than {@link #BOOKING_HORIZON}
 * from now: every slot ends by then. A group has the
 * facility to itself during its slots; individual bookings share it while there is
 * a place left.
 */
public final class BookingPolicy {

    // ---------------------------------------------------------------- The club

    /** When the facilities open. */
    public static final LocalTime OPENS = LocalTime.of(8, 0);
    /** The days the club opens: from Monday to Saturday, closed on Sundays. */
    public static final Set<DayOfWeek> OPEN_DAYS = Collections
            .unmodifiableSet(EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.SATURDAY));
    /** When they close: a slot may end at this time, not later. */
    public static final LocalTime CLOSES = LocalTime.of(20, 0);
    /** The step of the bookings: a slot starts and ends on the hour and lasts whole hours. */
    public static final Duration HOUR = Duration.ofHours(1);
    /** The most hours a booking may take, all its slots together, on the same day. */
    public static final int MAXIMUM_HOURS = 2;
    /** The least time between the starts of two bookings of one member. */
    public static final Duration MINIMUM_GAP = Duration.ofHours(24);
    /** How far ahead of now a booking can be made: every slot ends within it. */
    public static final Duration BOOKING_HORIZON = Duration.ofHours(72);
    /**
     * How long before it starts a booking can still change. The club sets none yet, so
     * a booking changes until it starts; a deadline will be a state of its own.
     */
    public static final Duration CHANGE_NOTICE = Duration.ZERO;

    // ---------------------------------------------------------------- When: one slot

    /** A slot lasts one whole hour or more. */
    public static final Rule<Stretch> WHOLE_HOURS = breaks("slots", "booking.time.length",
            slot -> !slot.start().isBefore(slot.end())
                    || Duration.between(slot.start(), slot.end()).toMinutes() % HOUR.toMinutes() != 0);
    /** A slot starts on the hour. */
    public static final Rule<Stretch> ON_THE_HOUR = breaks("slots", "booking.time.onTheHour",
            slot -> !slot.start().equals(slot.start().truncatedTo(ChronoUnit.HOURS)));
    /** A slot falls within the opening hours of its day. */
    public static final Rule<Stretch> WITHIN_OPENING_HOURS = breaks("slots", "booking.time.closed",
            slot -> slot.start().toLocalTime().isBefore(OPENS) || !slot.end().toLocalDate()
                    .equals(slot.start().toLocalDate()) || slot.end().toLocalTime().isAfter(CLOSES));
    /** A slot falls on a day the club opens. */
    public static final Rule<Stretch> ON_AN_OPEN_DAY = breaks("slots", "booking.time.closedDay",
            slot -> !OPEN_DAYS.contains(slot.start().getDayOfWeek()));
    /** When one slot can be. */
    public static final Rule<Stretch> SLOT_TIME = WHOLE_HOURS.then(all(ON_THE_HOUR, ON_AN_OPEN_DAY,
            WITHIN_OPENING_HOURS));

    // ---------------------------------------------------------------- When: the slots of a booking

    /** No more hours, all the slots together, than the most a booking takes. */
    public static final Rule<List<Stretch>> AT_MOST_THE_HOURS = breaks("slots", "booking.slots.tooMany",
            slots -> slots.stream().mapToLong(slot -> Duration.between(slot.start(), slot.end()).toMinutes())
                    .sum() > HOUR.toMinutes() * MAXIMUM_HOURS);
    /** Every slot on the same day. */
    public static final Rule<List<Stretch>> ON_ONE_DAY = breaks("slots", "booking.time.sameDay",
            slots -> slots.stream().map(slot -> slot.start().toLocalDate()).distinct().count() > 1);
    /** No hour taken twice. */
    public static final Rule<List<Stretch>> NO_HOUR_TWICE = breaks("slots", "booking.slots.repeated",
            BookingPolicy::anyTwoOverlap);
    /** Time booked without a break is one slot: two slots never touch. */
    public static final Rule<List<Stretch>> APART = breaks("slots", "booking.slots.together",
            BookingPolicy::anyTwoTouch);
    /** When the slots of a booking can be, wherever they fall compared with now. */
    public static final Rule<List<Stretch>> SCHEDULE = all(AT_MOST_THE_HOURS, ON_ONE_DAY, NO_HOUR_TWICE, APART,
            forEach(Function.identity(), SLOT_TIME));
    /** It starts later than now. */
    public static final Rule<BookingFacts> STARTS_LATER = breaks("slots", "booking.time.past",
            facts -> !facts.booking().getStart().isAfter(facts.now()));
    /** It ends within the horizon: judged on the slot that ends last. */
    public static final Rule<BookingFacts> WITHIN_THE_HORIZON = facts -> facts.slots().stream()
            .max(Comparator.comparing(Stretch::end)).map(withinTheHorizonOf(facts.now())::check)
            .orElseGet(ValidationResult::valid);

    // ---------------------------------------------------------------- Where

    /** No group holds the facility in the slot: a group has it to itself. */
    public static final Rule<SlotUse> NOT_HELD_BY_A_GROUP = breaks(SlotUse::property, "booking.facility.taken",
            SlotUse::heldByAGroup);
    /** A group finds the facility empty in the slot: nobody else may be there. */
    public static final Rule<SlotUse> EMPTY_FOR_A_GROUP = breaks(SlotUse::property, "booking.facility.inUse",
            use -> use.kind() == BookingKind.GROUP && !use.others().isEmpty());
    /** An individual booking finds a place left in the slot, when the capacity is known. */
    public static final Rule<SlotUse> A_PLACE_LEFT = breaks(SlotUse::property, "booking.facility.full",
            use -> use.kind() == BookingKind.INDIVIDUAL
                    && use.capacity().filter(capacity -> use.placesTaken() >= capacity).isPresent());
    /** Whether the facility has room for the booking in one slot. */
    public static final Rule<SlotUse> ROOM_IN_THE_SLOT = firstOf(NOT_HELD_BY_A_GROUP, EMPTY_FOR_A_GROUP,
            A_PLACE_LEFT);
    /** A work team covers the facility: nobody looks after one without a team, so it cannot be booked. */
    public static final Rule<Facility> STAFFED = breaks("facilityId", "booking.facility.unstaffed",
            facility -> facility.getWorkTeamId() == null);
    /** The facility holds everyone who attends, when its capacity is known. */
    public static final Rule<Occupancy> WITHIN_CAPACITY = breaks("attendees", "booking.attendees.capacity",
            occupancy -> occupancy.facility().knownCapacity().filter(capacity -> occupancy.attendees() > capacity)
                    .isPresent());

    // ---------------------------------------------------------------- Who

    /** The attendee is a member. */
    public static final Rule<AttendeeFacts> IS_MEMBER = breaks(AttendeeFacts::property, "booking.attendee.missing",
            attendee -> attendee.member().isEmpty());
    /** Their membership is active. Checked after {@link #IS_MEMBER}. */
    public static final Rule<AttendeeFacts> ACTIVE_MEMBERSHIP = breaks(AttendeeFacts::property,
            "booking.attendee.inactive", attendee -> attendee.member().filter(member -> member.isActive()).isEmpty());
    /** A pass for this facility can pay, or this attendance is already paid. */
    public static final Rule<AttendeeFacts> HAS_USES = breaks(AttendeeFacts::property, "booking.attendee.noUses",
            attendee -> !attendee.hasUses());
    /**
     * No other active booking of theirs starts closer than the minimum gap to the
     * start of this one, its first slot.
     */
    public static final Rule<AttendeeFacts> FAR_FROM_THEIR_BOOKINGS = breaks(AttendeeFacts::property,
            "booking.attendee.tooClose", attendee -> attendee.theirBookings().stream()
                    .filter(Booking::isActive).filter(other -> other.getId() != attendee.bookingId())
                    .anyMatch(other -> noStartBand(other).covers(attendee.start())));
    /** Someone who objects to being found is added by nobody but themselves. */
    public static final Rule<AttendeeFacts> FINDABLE = breaks(AttendeeFacts::property,
            "booking.attendee.notFindable", attendee -> !attendee.findable());
    /** Whether a member can attend this facility at all, whatever the time: for a whole day. */
    public static final Rule<AttendeeFacts> CAN_ATTEND = firstOf(IS_MEMBER, ACTIVE_MEMBERSHIP, HAS_USES);
    /** Whether a member can attend this booking. */
    public static final Rule<AttendeeFacts> ATTENDS = firstOf(IS_MEMBER, ACTIVE_MEMBERSHIP)
            .then(all(HAS_USES, FAR_FROM_THEIR_BOOKINGS));

    // ---------------------------------------------------------------- The booking itself

    /** The invariants of the booking: a facility, a booker, a slot and attendees that fit its kind. */
    public static final Rule<BookingFacts> WELL_FORMED = facts -> facts.booking().validate();
    /** The facility booked exists. */
    public static final Rule<BookingFacts> FACILITY_EXISTS = breaks("facilityId", "booking.facility.missing",
            facts -> facts.facility().isEmpty());
    /** Only a group booking has attendees to change. */
    public static final Rule<BookingFacts> IS_GROUP = breaks("bookingId", "booking.notGroup",
            facts -> facts.booking().getKind() != BookingKind.GROUP);

    /** It is still active. */
    public static final Rule<ChangeFacts> STILL_ACTIVE = breaks("status", "booking.cancelled",
            facts -> !facts.booking().isActive());
    /** It has not started: a booking that started is done. */
    public static final Rule<ChangeFacts> NOT_STARTED = breaks("start", "booking.done",
            facts -> facts.booking().hasStarted(facts.now()));
    /** The notice to change it has not passed. */
    public static final Rule<ChangeFacts> BEFORE_THE_NOTICE = breaks("start", "booking.change.tooLate",
            facts -> !facts.now().isBefore(facts.booking().getStart().minus(CHANGE_NOTICE)));
    /** The member who changes it made it. */
    public static final Rule<ChangeFacts> MADE_BY_THE_MEMBER = breaks("bookingId", "booking.notBooker",
            facts -> facts.booking().getBookerId() != facts.memberId());
    /** Nobody changed it since the member read it. */
    public static final Rule<ChangeFacts> UNCHANGED_SINCE_READ = breaks("bookingId", "booking.changed",
            facts -> facts.booking().getVersion() != facts.version());

    // ---------------------------------------------------------------- Operations

    /**
     * An hour the calendar offers as the first slot of a booking: the rules of
     * booking it alone, the gap of 24 hours of every attendee included.
     */
    public static final Rule<BookingFacts> AN_HOUR_AS_THE_FIRST = bookable(ATTENDS);
    /**
     * An hour the calendar offers after the first slot: the gap of 24 hours is
     * measured from the first slot, so it does not limit a later one.
     */
    public static final Rule<BookingFacts> AN_HOUR_AFTER_THE_FIRST = bookable(CAN_ATTEND);
    /** To make a booking. */
    public static final Rule<BookingFacts> TO_BOOK = WELL_FORMED.then(FACILITY_EXISTS).then(bookable(ATTENDS));
    /** To cancel a booking or change who attends it: the first reason it cannot change. */
    public static final Rule<ChangeFacts> TO_CHANGE = firstOf(STILL_ACTIVE, NOT_STARTED, BEFORE_THE_NOTICE,
            MADE_BY_THE_MEMBER, UNCHANGED_SINCE_READ);
    /** To change who attends a booking that can change, checking those who join. */
    public static final Rule<BookingFacts> TO_CHANGE_ATTENDEES = IS_GROUP.then(WELL_FORMED).then(FACILITY_EXISTS)
            .then(all(
                    WITHIN_CAPACITY.on(BookingFacts::occupancy),
                    forEach(BookingFacts::othersAttending, FINDABLE),
                    forEach(BookingFacts::attendees, ATTENDS)));

    private BookingPolicy() {
    }

    /**
     * The rules a booking of a facility that exists keeps: its time, the room in each
     * of its slots, the capacity and each attendee.
     *
     * @param attendee the rule each attendee keeps.
     * @return the rules.
     */
    private static Rule<BookingFacts> bookable(Rule<AttendeeFacts> attendee) {
        return all(
                STAFFED.on(facts -> facts.facility().orElseThrow()),
                firstOf(STARTS_LATER, WITHIN_THE_HORIZON).then(SCHEDULE.on(BookingFacts::slots)),
                forEach(BookingFacts::slotUses, ROOM_IN_THE_SLOT),
                WITHIN_CAPACITY.on(BookingFacts::occupancy),
                forEach(BookingFacts::othersAttending, FINDABLE),
                forEach(BookingFacts::attendees, attendee));
    }

    // ---------------------------------------------------------------- Bands of time

    /**
     * The first moment a booking can start: the next hour after now, since a booking
     * has to start later than now and its slots start on the hour.
     *
     * @param now current date and time.
     * @return the first start {@link #STARTS_LATER} and {@link #ON_THE_HOUR} accept.
     */
    public static LocalDateTime firstStart(LocalDateTime now) {
        assert now != null : "the time cannot be null";
        return now.truncatedTo(ChronoUnit.HOURS).plusHours(1);
    }

    /**
     * The last moment a booking can end: the horizon after now.
     *
     * @param now current date and time.
     * @return the latest end {@link #WITHIN_THE_HORIZON} accepts.
     */
    public static LocalDateTime lastEnd(LocalDateTime now) {
        assert now != null : "the time cannot be null";
        return now.plus(BOOKING_HORIZON);
    }

    /**
     * A slot ends within the horizon of a moment: no later than {@link #lastEnd}.
     *
     * @param now current date and time.
     * @return the rule a slot keeps when it can be booked at that moment.
     */
    public static Rule<Stretch> withinTheHorizonOf(LocalDateTime now) {
        assert now != null : "the time cannot be null";
        LocalDateTime last = lastEnd(now);
        return breaks("slots", "booking.time.tooFar", slot -> slot.end().isAfter(last));
    }

    /**
     * Where no booking of the attendees of another may start: closer than the minimum
     * gap to its start. Exactly the gap is enough, so the band begins the minute
     * after. It limits only the start, the first slot: a later slot may fall inside.
     *
     * @param other an active booking of an attendee.
     * @return the band {@link #FAR_FROM_THEIR_BOOKINGS} refuses a start in.
     */
    public static Stretch noStartBand(Booking other) {
        assert other != null : "the booking cannot be null";
        return new Stretch(other.getStart().minus(MINIMUM_GAP).plusMinutes(1), other.getStart().plus(MINIMUM_GAP));
    }

    /**
     * The hours of a slot: when each of its whole hours starts.
     *
     * @param slot the slot.
     * @return the start of each hour, in order; none when the slot has no length.
     */
    public static List<LocalDateTime> hoursOf(Stretch slot) {
        assert slot != null : "the slot cannot be null";
        List<LocalDateTime> hours = new ArrayList<>();
        for (LocalDateTime hour = slot.start(); hour.isBefore(slot.end()); hour = hour.plus(HOUR))
            hours.add(hour);
        return hours;
    }

    /**
     * The slots some hours make: hours next to each other join into one slot, and a
     * break between them starts another.
     *
     * @param starts when each hour starts, in any order, without repeats.
     * @return the slots, the first one first.
     */
    public static List<Stretch> slotsOf(List<LocalDateTime> starts) {
        assert starts != null : "the hours cannot be null";
        List<Stretch> slots = new ArrayList<>();
        for (LocalDateTime start : starts.stream().distinct().sorted().toList()) {
            int last = slots.size() - 1;
            if (last >= 0 && slots.get(last).end().equals(start))
                slots.set(last, new Stretch(slots.get(last).start(), start.plus(HOUR)));
            else
                slots.add(new Stretch(start, start.plus(HOUR)));
        }
        return slots;
    }

    /** Whether one slot ends right where another starts. */
    private static boolean anyTwoTouch(List<Stretch> slots) {
        for (int one = 0; one < slots.size(); one++)
            for (int other = 0; other < slots.size(); other++)
                if (one != other && slots.get(one).end().equals(slots.get(other).start()))
                    return true;
        return false;
    }

    private static boolean anyTwoOverlap(List<Stretch> slots) {
        for (int one = 0; one < slots.size(); one++)
            for (int other = one + 1; other < slots.size(); other++)
                if (slots.get(one).start().isBefore(slots.get(other).end())
                        && slots.get(other).start().isBefore(slots.get(one).end()))
                    return true;
        return false;
    }
}
