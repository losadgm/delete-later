package ips103.app.domain.validation.booking;

import ips103.app.domain.value.MemberCategory;
import static ips103.app.domain.validation.booking.TestSlots.hours;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.Booking;
import ips103.app.domain.entity.BookingAttendee;
import ips103.app.domain.entity.BookingSlot;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.value.FacilityType;
import ips103.app.domain.entity.Member;
import ips103.app.domain.validation.ValidationError;
import ips103.app.domain.validation.ValidationResult;
import ips103.app.domain.value.BookingKind;
import ips103.app.domain.value.BookingStatus;

/**
 * Unit tests of the rules of the bookings, each rule on its own facts and each
 * operation as the rules compose it.
 */
class BookingPolicyTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 2, 9, 0);
    private static final LocalDateTime TOMORROW_TEN = LocalDateTime.of(2026, 11, 3, 10, 0);
    /** The padel court, which a team covers: a facility without one cannot be booked. */
    private static final Facility PADEL = new Facility(1, 1, "Padel court", 1L, 4, "padel-court",
            FacilityType.COURT);

    @Test
    void keepsTheRulesOfTheClub() {
        assertEquals(LocalTime.of(8, 0), BookingPolicy.OPENS);
        assertEquals(LocalTime.of(20, 0), BookingPolicy.CLOSES);
        assertEquals(Duration.ofHours(1), BookingPolicy.HOUR);
        assertEquals(2, BookingPolicy.MAXIMUM_HOURS);
        assertEquals(Duration.ofHours(24), BookingPolicy.MINIMUM_GAP);
        assertEquals(Duration.ofHours(72), BookingPolicy.BOOKING_HORIZON);
        assertEquals(Duration.ZERO, BookingPolicy.CHANGE_NOTICE, "a booking changes until it starts");
    }

    @Test
    void refusesAnHourThatIsNotWholeNotOnTheHourOrOutsideTheOpeningHours() {
        assertEquals(List.of("booking.time.length"), BookingPolicy.SLOT_TIME.codes(new Stretch(at(10),
                at(10).plusMinutes(90))));
        assertEquals(List.of("booking.time.onTheHour"), BookingPolicy.SCHEDULE.codes(hours(at(10).plusMinutes(15))));
        assertEquals(List.of("booking.time.closed"), BookingPolicy.SCHEDULE.codes(hours(at(7))));
        assertEquals(List.of("booking.time.closed"), BookingPolicy.SCHEDULE.codes(hours(at(20))));
    }

    @Test
    void opensFromMondayToSaturdayAndClosesOnSundays() {
        LocalDateTime saturday = LocalDateTime.of(2026, 11, 14, 10, 0);
        LocalDateTime sunday = saturday.plusDays(1);

        assertTrue(BookingPolicy.SLOT_TIME.holds(new Stretch(saturday, saturday.plusHours(1))));
        assertEquals(List.of("booking.time.closedDay"), BookingPolicy.SLOT_TIME.codes(new Stretch(sunday,
                sunday.plusHours(1))));
        assertEquals(java.util.EnumSet.range(java.time.DayOfWeek.MONDAY, java.time.DayOfWeek.SATURDAY),
                BookingPolicy.OPEN_DAYS);
    }

    @Test
    void refusesAFacilityThatNoTeamCovers() {
        Facility unstaffed = new Facility(3, 1, "Football court", null, 32, "football-court", FacilityType.FIELD);

        assertTrue(BookingPolicy.STAFFED.holds(PADEL));
        assertEquals(List.of("booking.facility.unstaffed"), BookingPolicy.STAFFED.codes(unstaffed));
    }

    @Test
    void refusesMoreHoursThanTheClubAllowsOnAnotherDayOrTwice() {
        assertEquals(List.of("booking.slots.tooMany"), BookingPolicy.SCHEDULE.codes(hours(at(9), at(11), at(13))));
        assertEquals(List.of("booking.time.sameDay"), BookingPolicy.SCHEDULE.codes(hours(at(9), at(9).plusDays(1))));
        assertEquals(List.of("booking.slots.repeated"), BookingPolicy.SCHEDULE.codes(hours(at(9), at(9))));
    }

    @Test
    void countsThePlacesOfALongSlotInItsBusiestHour() {
        SlotUse twoHours = new SlotUse(0, new Stretch(at(10), at(12)), BookingKind.INDIVIDUAL, Optional.of(2),
                List.of(booking(BookingKind.INDIVIDUAL, at(10)), booking(BookingKind.INDIVIDUAL, at(11))));

        assertEquals(1, twoHours.placesTaken(), "one booking each hour takes one place, not two");
        assertTrue(BookingPolicy.A_PLACE_LEFT.holds(twoHours));
    }

    @Test
    void wantsTimeWithoutABreakAsOneSlot() {
        assertEquals(List.of("booking.slots.together"), BookingPolicy.SCHEDULE.codes(hours(at(10), at(11))),
                "two slots that touch are one");
        assertEquals(List.of(new Stretch(at(10), at(12)), new Stretch(at(15), at(16))),
                BookingPolicy.slotsOf(List.of(at(15), at(11), at(10))), "the hours join where there is no break");
        assertEquals(List.of(at(10), at(11)), BookingPolicy.hoursOf(new Stretch(at(10), at(12))));
    }

    @Test
    void refusesAStartThatIsNotLaterThanNowAndSaysOnlyThat() {
        BookingFacts past = facts(booking(BookingKind.INDIVIDUAL, NOW, NOW.plusMinutes(30)), List.of(), List.of());

        assertEquals(List.of("booking.time.past"), BookingPolicy.TO_BOOK.codes(past),
                "the schedule of a booking in the past is not worth saying");
    }

    @Test
    void booksUpToTheHorizonAndNothingThatEndsBeyondIt() {
        LocalDateTime lastEnd = BookingPolicy.lastEnd(NOW);

        assertEquals(List.of(), BookingPolicy.TO_BOOK.codes(facts(booking(BookingKind.INDIVIDUAL,
                lastEnd.minusHours(1)), List.of(), List.of())), "an hour that ends right at the horizon");
        assertEquals(List.of("booking.time.tooFar"), BookingPolicy.TO_BOOK.codes(facts(booking(
                BookingKind.INDIVIDUAL, lastEnd.minusHours(1), lastEnd.plusHours(1)), List.of(), List.of())),
                "a later slot that ends beyond it");
    }

    @Test
    void letsAGroupHaveTheFacilityToItself() {
        List<Booking> oneAlone = List.of(other(9, BookingKind.INDIVIDUAL));
        List<Booking> aGroup = List.of(other(9, BookingKind.GROUP));

        assertEquals(List.of("booking.facility.inUse"), BookingPolicy.ROOM_IN_THE_SLOT.codes(use(BookingKind.GROUP,
                oneAlone)), "a group needs the facility empty");
        assertEquals(List.of("booking.facility.taken"), BookingPolicy.ROOM_IN_THE_SLOT.codes(use(BookingKind.GROUP,
                aGroup)));
        assertEquals(List.of("booking.facility.taken"),
                BookingPolicy.ROOM_IN_THE_SLOT.codes(use(BookingKind.INDIVIDUAL, aGroup)),
                "and no individual booking finds a place in a group's hour");
        assertTrue(BookingPolicy.ROOM_IN_THE_SLOT.holds(use(BookingKind.GROUP, List.of())));
    }

    @Test
    void holdsNoMoreAttendeesThanTheCapacityOfTheFacility() {
        assertTrue(BookingPolicy.WITHIN_CAPACITY.holds(new Occupancy(PADEL, 4)));
        assertEquals(List.of("booking.attendees.capacity"),
                BookingPolicy.WITHIN_CAPACITY.codes(new Occupancy(PADEL, 5)));
        assertTrue(BookingPolicy.WITHIN_CAPACITY.holds(new Occupancy(new Facility(2, 1, "Hall", null, null, "hall",
                FacilityType.OTHER), 500)),
                "a capacity not known limits nothing");
    }

    @Test
    void asksEveryAttendeeForAUseAndTwentyFourHoursFromTheirOtherBookings() {
        Booking close = otherAt(TOMORROW_TEN.plusHours(23), BookingKind.INDIVIDUAL, 9);
        Booking farEnough = otherAt(TOMORROW_TEN.plusHours(24), BookingKind.INDIVIDUAL, 10);
        Booking cancelled = otherAt(TOMORROW_TEN.minusHours(2), BookingKind.INDIVIDUAL, 11);
        cancelled.setStatus(BookingStatus.CANCELLED);

        assertTrue(BookingPolicy.ATTENDS.holds(attendee(0, true, List.of(farEnough, cancelled))),
                "exactly 24 hours is enough, and a cancelled booking does not count");
        assertEquals(List.of("booking.attendee.noUses", "booking.attendee.tooClose"),
                BookingPolicy.ATTENDS.codes(attendee(1, false, List.of(close))), "every reason of the attendee");
        assertEquals("attendees[1]", BookingPolicy.ATTENDS.check(attendee(1, false, List.of(close))).errors().get(0)
                .property(), "it points at the attendee");
    }

    @Test
    void booksOnlyAWellFormedBookingOfAFacilityThatExists() {
        Booking group = booking(BookingKind.GROUP, at(10));
        group.getAttendees().remove(1);

        assertEquals(List.of("booking.attendees.group"), BookingPolicy.TO_BOOK.codes(facts(group, List.of(),
                List.of())), "a group of one is refused before anything else is looked at");
        Booking alone = booking(BookingKind.INDIVIDUAL, at(10));
        assertEquals(List.of("booking.facility.missing"), BookingPolicy.TO_BOOK.codes(new BookingFacts(alone, NOW,
                Optional.empty(), List.of(), List.of())));
        assertTrue(BookingPolicy.TO_BOOK.holds(facts(alone, List.of(), List.of(attendee(0, true, List.of())))));
        Booking noHours = booking(BookingKind.INDIVIDUAL);
        assertEquals(List.of("booking.time.required"), BookingPolicy.TO_BOOK.codes(facts(noHours, List.of(),
                List.of())));
    }

    @Test
    void letsABookingChangeUntilItStartsForWhoMadeItAsTheyReadIt() {
        Booking booking = booking(BookingKind.INDIVIDUAL, TOMORROW_TEN);

        assertTrue(BookingPolicy.TO_CHANGE.holds(change(booking, 1, 0, TOMORROW_TEN.minusMinutes(1))));
        assertEquals(List.of("booking.done"), BookingPolicy.TO_CHANGE.codes(change(booking, 1, 0, TOMORROW_TEN)),
                "a booking whose first hour started is done, whatever notice the club sets");
        assertEquals(List.of("booking.notBooker"), BookingPolicy.TO_CHANGE.codes(change(booking, 2, 0, NOW)));
        assertEquals(List.of("booking.changed"), BookingPolicy.TO_CHANGE.codes(change(booking, 1, 3, NOW)));
        booking.setStatus(BookingStatus.CANCELLED);
        assertEquals(List.of("booking.cancelled"), BookingPolicy.TO_CHANGE.codes(change(booking, 2, 0, NOW)),
                "the first reason: a cancelled booking says so before saying whose it is");
    }

    @Test
    void changesTheAttendeesOfAGroupOnly() {
        assertEquals(List.of("booking.notGroup"), BookingPolicy.TO_CHANGE_ATTENDEES.codes(facts(
                booking(BookingKind.INDIVIDUAL, at(10)), List.of(), List.of())));
    }

    private static List<String> codes(ValidationResult result) {
        return result.errors().stream().map(ValidationError::code).toList();
    }

    private static List<String> rules(ValidationResult result) {
        return result.errors().stream().map(error -> error.property() + ":" + error.code()).toList();
    }

    private static BookingFacts facts(Booking booking, List<Booking> sharing, List<AttendeeFacts> attendees) {
        return new BookingFacts(booking, NOW, Optional.of(PADEL), sharing, attendees);
    }

    private static SlotUse use(BookingKind kind, List<Booking> others) {
        return new SlotUse(0, new Stretch(at(10), at(11)), kind, PADEL.knownCapacity(), others);
    }

    private static ChangeFacts change(Booking booking, long memberId, int version, LocalDateTime now) {
        return new ChangeFacts(booking, memberId, version, now);
    }

    private static AttendeeFacts attendee(int index, boolean hasUses, List<Booking> theirs) {
        return new AttendeeFacts(index, 7, Optional.of(member(true)), hasUses, theirs, TOMORROW_TEN, 0, true);
    }

    private static Member member(boolean active) {
        return new Member(7, 1, 1, 1, "12345678Z", "Ana", "Lopez", "ana@example.com", "Street 1", "", active, MemberCategory.STANDARD, false);
    }

    /** Another booking of the facility at 10:00 tomorrow, with an id of its own. */
    private static Booking other(long id, BookingKind kind) {
        return otherAt(at(10), kind, id);
    }

    private static Booking otherAt(LocalDateTime start, BookingKind kind, long id) {
        Booking other = booking(kind, start);
        other.setId(id);
        other.setBookerId(id);
        return other;
    }

    private static LocalDateTime at(int hour) {
        return TOMORROW_TEN.toLocalDate().atTime(hour, 0);
    }

    /** A booking of the member 1, with a group of two when it is a group, of one hour at each start. */
    private static Booking booking(BookingKind kind, LocalDateTime... starts) {
        List<BookingAttendee> attendees = new ArrayList<>(List.of(new BookingAttendee(0, 0, 0, 1, 1)));
        if (kind == BookingKind.GROUP)
            attendees.add(new BookingAttendee(0, 0, 0, 2, 2));
        List<BookingSlot> slots = new ArrayList<>();
        for (LocalDateTime start : starts)
            slots.add(new BookingSlot(0, 0, 0, start, start.plusHours(1)));
        return new Booking(0, 0, 1, 1, kind, BookingStatus.ACTIVE, NOW, NOW, attendees, slots);
    }
}
