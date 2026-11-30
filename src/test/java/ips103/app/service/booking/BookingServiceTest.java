package ips103.app.service.booking;

import ips103.app.domain.value.MemberCategory;
import static ips103.app.domain.validation.booking.TestSlots.hours;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ips103.app.domain.validation.booking.Stretch;
import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Booking;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.Member;
import ips103.app.domain.entity.Pass;
import ips103.app.domain.entity.User;
import ips103.app.domain.entity.User.Role;
import ips103.app.domain.validation.ValidationError;
import ips103.app.domain.validation.booking.BookingPolicy;
import ips103.app.domain.value.BookingCriteria;
import ips103.app.domain.value.BookingKind;
import ips103.app.domain.value.Page;
import ips103.app.persistence.memory.InMemoryCommandExecutor;
import ips103.app.persistence.memory.InMemoryUnitOfWork;
import ips103.app.service.auth.session.Principal;
import ips103.app.service.booking.BookingService.BookableMember;
import ips103.app.service.booking.BookingService.BookingSummary;
import ips103.app.service.booking.BookingService.FacilityDay;
import ips103.app.service.booking.BookingService.HourSlot;
import ips103.app.service.booking.BookingService.Reason;
import ips103.app.service.booking.impl.command.FindAvailability;
import ips103.app.service.exceptions.AccessDeniedException;
import ips103.app.service.exceptions.BusinessException;

/**
 * Tests of the booking use cases through the guard, against the in-memory adapter.
 */
class BookingServiceTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 2, 9, 0);
    private static final LocalDateTime TEN = LocalDateTime.of(2026, 11, 3, 10, 0);

    private InMemoryUnitOfWork work;
    private CompositionRoot root;
    private long pool;
    private long ana;
    private long bea;
    private long carl;

    @BeforeEach
    void setUp() {
        work = new InMemoryUnitOfWork();
        root = new CompositionRoot(new InMemoryCommandExecutor(work));
        root.clock.set(NOW, ZoneOffset.UTC);
        Facility facility = new Facility();
        facility.setName("Pool");
        // A facility no team covers cannot be booked.
        facility.setWorkTeamId(work.forWorkTeams().create("Team Pool"));
        pool = work.forFacilities().add(facility).getId();
        ana = member("12345678Z", "Ana");
        bea = member("11111111H", "Bea");
        carl = member("22222222J", "Carl");
        signIn(ana);
    }

    @Test
    void booksAloneSpendingAUseOfTheOldestPass() throws BusinessException {
        Pass older = pass(ana, 5, LocalDate.of(2026, 1, 1));
        Pass newer = pass(ana, 10, LocalDate.of(2026, 6, 1));

        Booking booking = individual(TEN);

        assertEquals(List.of(ana), booking.attendeeIds());
        assertEquals(older.getId(), booking.getAttendees().get(0).getPassId(), "the oldest pass pays");
        assertEquals(4, work.forPasses().findById(older.getId()).orElseThrow().getUsesLeft());
        assertEquals(10, work.forPasses().findById(newer.getId()).orElseThrow().getUsesLeft());
        assertEquals(14, root.bookings.usesLeft(ana));
        assertEquals(1, root.bookings.myBookings(ana).size());
    }

    @Test
    void booksForAGroupSpendingAUseOfEachAttendee() throws BusinessException {
        pass(ana, 5, LocalDate.of(2026, 1, 1));
        pass(bea, 5, LocalDate.of(2026, 1, 1));
        pass(carl, 10, LocalDate.of(2026, 1, 1));

        Booking booking = root.bookings.book(ana, pool, BookingKind.GROUP,
                List.of(new Stretch(TEN, TEN.plusHours(2))), List.of(ana, bea, carl));

        assertEquals(List.of(ana, bea, carl), booking.attendeeIds());
        assertEquals(1, booking.getSlots().size(), "two hours without a break are one slot");
        assertEquals(4, work.forPasses().usesLeftOf(ana));
        assertEquals(4, work.forPasses().usesLeftOf(bea), "each attendee pays from their own pass");
        assertEquals(9, work.forPasses().usesLeftOf(carl), "one use for the booking, whatever its hours");
        signIn(bea);
        assertEquals(1, root.bookings.myBookings(bea).size(), "the booking is also the attendees' booking");
    }

    @Test
    void refusesAGroupWhenAnAttendeeHasNoUsesAndSpendsNothing() {
        pass(ana, 5, LocalDate.of(2026, 1, 1));
        pass(bea, 5, LocalDate.of(2026, 1, 1));

        BusinessException refused = assertThrows(BusinessException.class, () -> root.bookings.book(ana, pool,
                BookingKind.GROUP, hours(TEN), List.of(ana, bea, carl)));

        assertEquals(List.of("attendees[2]:booking.attendee.noUses"), rules(refused));
        assertEquals(0, work.forBookings().count(), "nothing is booked");
        assertEquals(5, work.forPasses().usesLeftOf(ana), "nobody pays for a booking that was refused");
        assertEquals(5, work.forPasses().usesLeftOf(bea));
    }

    @Test
    void keepsTwentyFourHoursBetweenTheFirstHoursOfTwoBookingsOfAMember() throws BusinessException {
        pass(ana, 10, LocalDate.of(2026, 1, 1));
        pass(bea, 10, LocalDate.of(2026, 1, 1));
        individual(TEN);

        assertEquals(List.of("attendees[0]:booking.attendee.tooClose"),
                rules(assertThrows(BusinessException.class, () -> individual(TEN.plusHours(23)))));
        individual(TEN.plusHours(24));

        signIn(bea);
        BusinessException group = assertThrows(BusinessException.class, () -> root.bookings.book(bea, pool,
                BookingKind.GROUP, hours(TEN.plusHours(5)), List.of(bea, ana)));
        assertEquals(List.of("attendees[1]:booking.attendee.tooClose"), rules(group),
                "no member of a group may have another booking that close");
    }

    @Test
    void sharesAFacilityBetweenIndividualBookingsWhileItHasPlacesLeft() throws BusinessException {
        long court = court(2);
        for (long member : List.of(ana, bea, carl))
            pass(member, court, 5, LocalDate.of(2026, 1, 1));
        individual(ana, court, TEN);
        individual(bea, court, TEN);

        BusinessException full = assertThrows(BusinessException.class, () -> individual(carl, court, TEN));
        assertEquals(List.of("slots[0]:booking.facility.full"), rules(full), "two places, both taken");
        individual(carl, court, TEN.plusHours(1));
        assertEquals(3, work.forBookings().count(), "an hour later there is room again");

        FacilityDay day = root.bookings.availability(carl, TEN.toLocalDate()).get(1);
        assertEquals(2, hour(day, TEN).placesTaken());
        assertEquals(Optional.of(0L), day.placesLeft(hour(day, TEN)));
        assertEquals(List.of("booking.facility.full"), codes(hour(day, TEN).afterFirst()));
    }

    @Test
    void letsAMemberBookOnlyInTheirOwnName() {
        pass(bea, 5, LocalDate.of(2026, 1, 1));

        assertEquals(AccessDeniedException.Reason.ANOTHER_SUBJECT, assertThrows(AccessDeniedException.class,
                () -> root.bookings.book(bea, pool, BookingKind.INDIVIDUAL, hours(TEN), List.of(bea))).reason());
        assertThrows(AccessDeniedException.class, () -> root.bookings.myBookings(bea));
        root.session.logout();
        assertEquals(AccessDeniedException.Reason.NO_SESSION,
                assertThrows(AccessDeniedException.class, () -> root.bookings.listFacilities()).reason());
    }

    @Test
    void refusesAMemberWithoutAnActiveMembershipAndDoesNotOfferThem() throws BusinessException {
        pass(ana, 5, LocalDate.of(2026, 1, 1));
        pass(bea, 5, LocalDate.of(2026, 1, 1));
        work.forMembers().deactivate(bea);

        assertEquals(List.of("attendees[1]:booking.attendee.inactive"), rules(assertThrows(BusinessException.class,
                () -> root.bookings.book(ana, pool, BookingKind.GROUP, hours(TEN), List.of(ana, bea)))));
        assertEquals(List.of("Ana L.", "Carl L."),
                root.bookings.listMembers().stream().map(BookableMember::shortName).toList());
        assertTrue(root.bookings.hasActiveMembership(ana));
        signIn(bea);
        assertEquals(false, root.bookings.hasActiveMembership(bea));
    }

    @Test
    void showsEveryHourOfEveryFacilityAndWhyItCannotBeBooked() throws BusinessException {
        long court = court(4);
        pass(ana, court, 5, LocalDate.of(2026, 1, 1));
        pass(ana, 5, LocalDate.of(2026, 1, 1));
        pass(bea, 5, LocalDate.of(2026, 1, 1));
        individual(bea, pool, TEN);
        signIn(ana);

        List<FacilityDay> tomorrow = root.bookings.availability(ana, TEN.toLocalDate());

        assertEquals(List.of(pool, court), tomorrow.stream().map(day -> day.facility().getId()).toList());
        FacilityDay poolDay = tomorrow.get(0);
        assertEquals(TEN.withHour(8), poolDay.opens());
        assertEquals(TEN.withHour(20), poolDay.closes());
        assertEquals(12, poolDay.hours().size(), "one hour each, from 08:00 to 19:00");
        assertTrue(hour(poolDay, TEN).isFree(), "an individual booking shares the pool with bea's");
        assertEquals(1, hour(poolDay, TEN).placesTaken());
        assertEquals(Optional.empty(), poolDay.placesLeft(hour(poolDay, TEN)), "the pool limits no places");

        FacilityDay forAGroup = root.bookings.availability(ana, TEN.toLocalDate(), BookingKind.GROUP, List.of(bea))
                .get(0);
        assertFalse(hour(forAGroup, TEN).afterFirst().isEmpty(), "a group finds the pool in use");

        FacilityDay today = root.bookings.availability(ana, NOW.toLocalDate()).get(0);
        assertEquals(List.of("booking.time.past"), codes(hour(today, NOW).asFirst()), "the hour in progress is gone");
        assertTrue(hour(today, NOW.plusHours(1)).isFree(), "the next one is still to come");
    }

    @Test
    void listsTheMembersByTheirNumberAndShortNameWhenTheyHaveNoAccount() throws BusinessException {
        assertEquals(List.of("#" + ana + " (Ana L.)", "#" + bea + " (Bea L.)", "#" + carl + " (Carl L.)"),
                root.bookings.listMembers().stream().map(BookableMember::label).toList());
    }

    @Test
    void listsAMemberWithAnAccountByTheirUsernameAndNeverByTheirEmail() throws BusinessException {
        long person = work.forMembers().findById(ana).orElseThrow().getPersonId();
        work.forUsers().save(new User(0, 0, person, "ana_lopez", Role.MEMBER));

        List<String> labels = root.bookings.listMembers().stream().map(BookableMember::label).toList();

        assertEquals("ana_lopez (Ana L.)", labels.get(0));
        assertTrue(labels.stream().noneMatch(label -> label.contains("@")), labels.toString());
    }

    @Test
    void pagesTheBookingsOfTheMemberAndKeepsWhenEachWasMadeAndChanged() throws BusinessException {
        pass(ana, 10, LocalDate.of(2026, 1, 1));
        Booking first = individual(TEN);
        root.clock.set(NOW.plusHours(1), ZoneOffset.UTC);
        Booking second = individual(TEN.plusDays(1));

        assertEquals(NOW, first.getCreatedAt(), "made at the time of the clock");
        assertEquals(first.getCreatedAt(), first.getUpdatedAt(), "and not changed since");

        Page<BookingSummary> byCreation = root.bookings.pageOfMyBookings(ana, new BookingCriteria(Optional.empty(),
                BookingCriteria.State.ANY, BookingCriteria.SortableColumns.CREATED, true), 0, 1);
        assertEquals(2, byCreation.getTotalElements());
        assertEquals(List.of(first.getId()), byCreation.getContent().stream().map(BookingSummary::id).toList(),
                "a page of one, the first made");
        assertTrue(byCreation.hasNext());

        signIn(bea);
        assertThrows(BusinessException.class, () -> root.bookings.pageOfMyBookings(ana, new BookingCriteria(), 0, 10),
                "only ana reads her bookings");
        assertEquals(second.getId(), work.forBookings().findById(second.getId()).orElseThrow().getId());
    }

    @Test
    void listsTheBookingsWithTheirNamesTheirHoursAndTheirStateAsTheClockSaysIt() throws BusinessException {
        pass(ana, 10, LocalDate.of(2026, 1, 1));
        pass(bea, 10, LocalDate.of(2026, 1, 1));
        root.bookings.book(ana, pool, BookingKind.GROUP, hours(TEN, TEN.plusHours(3)), List.of(ana, bea));
        work.forMembers().deactivate(bea);

        BookingSummary group = root.bookings.pageOfMyBookings(ana, new BookingCriteria(), 0, 10).getContent()
                .get(0);
        assertEquals("Pool", group.facilityName());
        assertEquals(List.of(TEN, TEN.plusHours(3)), group.slots().stream().map(slot -> slot.start()).toList());
        assertEquals("Ana L.", group.booker().shortName());
        assertEquals(List.of("#" + ana + " (Ana L.)", "#" + bea + " (Bea L.)"),
                group.attendees().stream().map(BookingService.Attendee::label).toList(),
                "bea, whose membership ended, still reads by her name");
        assertEquals(BookingSummary.State.ACTIVE, group.state());

        root.clock.set(TEN, ZoneOffset.UTC);
        assertEquals(BookingSummary.State.DONE,
                root.bookings.pageOfMyBookings(ana, new BookingCriteria(), 0, 10).getContent().get(0).state(),
                "a booking whose first hour started is done");
    }

    @Test
    void checksABookingWithEveryRuleWithoutMakingIt() throws BusinessException {
        pass(ana, 5, LocalDate.of(2026, 1, 1));
        pass(bea, 5, LocalDate.of(2026, 1, 1));

        root.bookings.check(ana, pool, BookingKind.GROUP, hours(TEN), List.of(ana, bea));
        assertEquals(0, work.forBookings().count(), "checking makes nothing");
        assertEquals(5, work.forPasses().usesLeftOf(ana), "and spends nothing");
        assertEquals(5, work.forPasses().usesLeftOf(bea));

        BusinessException refused = assertThrows(BusinessException.class, () -> root.bookings.check(ana, pool,
                BookingKind.GROUP, hours(TEN), List.of(ana, carl)));
        assertEquals(List.of("attendees[1]:booking.attendee.noUses"), rules(refused),
                "the same rules as booking, attendee by attendee");
    }

    @Test
    void listsEveryMemberWithTheUsesLeftOnTheirPasses() throws BusinessException {
        pass(ana, 5, LocalDate.of(2026, 1, 1));
        pass(ana, 10, LocalDate.of(2026, 2, 1));

        assertEquals(15, root.bookings.listMembers().stream().filter(member -> member.memberId() == ana)
                .findFirst().orElseThrow().usesLeft());
        assertEquals(0, root.bookings.listMembers().stream().filter(member -> member.memberId() == carl)
                .findFirst().orElseThrow().usesLeft());
    }

    @Test
    void refusesAFacilityNoTeamLooksAfterAndSaysItForTheWholeDay() throws BusinessException {
        pass(ana, 5, LocalDate.of(2026, 1, 1));
        Facility hall = new Facility();
        hall.setName("Hall");
        long unstaffed = work.forFacilities().add(hall).getId();
        pass(ana, unstaffed, 5, LocalDate.of(2026, 1, 1));

        assertEquals(List.of("facilityId:booking.facility.unstaffed"), rules(assertThrows(BusinessException.class,
                () -> root.bookings.book(ana, unstaffed, BookingKind.INDIVIDUAL, hours(TEN), List.of(ana)))));
        FacilityDay day = root.bookings.availability(ana, TEN.toLocalDate()).stream()
                .filter(found -> found.facility().getId() == unstaffed).findFirst().orElseThrow();
        assertEquals(List.of("booking.facility.unstaffed"), codes(day.dayReasons()));
        assertFalse(hour(day, TEN).isFree());
        assertEquals(0, work.forBookings().count(), "nothing is booked");
    }

    @Test
    void judgesTheHoursForTheClubAsForAMemberWhoNothingLimits() throws BusinessException {
        pass(ana, 5, LocalDate.of(2026, 1, 1));
        individual(TEN);
        // A day later, so the whole day asked falls within the horizon.
        root.clock.set(NOW.plusDays(1), ZoneOffset.UTC);

        List<FacilityDay> forAna = root.bookings.availability(ana, TEN.toLocalDate().plusDays(2));
        List<FacilityDay> forTheClub = FindAvailability.forTheClub(TEN.toLocalDate().plusDays(2), root.clock)
                .execute(work);

        assertEquals(forAna.get(0).hours().stream().map(HourSlot::isFree).toList(),
                forTheClub.get(0).hours().stream().map(HourSlot::isFree).toList());
        assertEquals(List.of(), forTheClub.get(0).dayReasons(), "nobody attends, so no attendee stops the day");
    }

    @Test
    void closesEveryFacilityOnSundays() throws BusinessException {
        pass(ana, 5, LocalDate.of(2026, 1, 1));
        LocalDateTime sunday = LocalDateTime.of(2026, 11, 8, 10, 0);
        root.clock.set(sunday.minusDays(2), ZoneOffset.UTC);

        assertEquals(List.of("slots:booking.time.closedDay"), rules(assertThrows(BusinessException.class,
                () -> individual(sunday))));
        assertEquals(List.of("booking.time.closedDay"),
                codes(root.bookings.availability(ana, sunday.toLocalDate()).get(0).dayReasons()));
    }

    @Test
    void refusesWhatEndsBeyondTheHorizonAndSaysItForTheDaysAhead() throws BusinessException {
        pass(ana, 5, LocalDate.of(2026, 1, 1));
        LocalDateTime lastEnd = BookingPolicy.lastEnd(NOW);

        assertEquals(List.of("slots:booking.time.tooFar"), rules(assertThrows(BusinessException.class,
                () -> individual(lastEnd))));
        assertEquals(0, work.forBookings().count(), "nothing is booked");
        assertEquals(5, work.forPasses().usesLeftOf(ana), "and nothing is spent");

        FacilityDay lastDay = root.bookings.availability(ana, lastEnd.toLocalDate()).get(0);
        assertTrue(hour(lastDay, lastEnd.minusHours(1)).isFree(), "the hour that ends at the horizon is free");
        assertEquals(List.of("booking.time.tooFar"), codes(hour(lastDay, lastEnd).asFirst()));
        assertEquals(List.of(), lastDay.dayReasons(), "part of the day can still be booked");
        assertEquals(List.of("booking.time.tooFar"),
                codes(root.bookings.availability(ana, lastEnd.toLocalDate().plusDays(1)).get(0).dayReasons()),
                "a day beyond the horizon says it for the whole day");
    }

    @Test
    void wrongFacilityPassCannotPayAndCalendarAgreesWithCheckAndSubmission() throws BusinessException {
        long court = court(4);
        Pass other = pass(ana, court, 5, LocalDate.of(2026, 1, 1));
        assertEquals(List.of("attendees[0]:booking.attendee.noUses"), rules(assertThrows(BusinessException.class,
                () -> root.bookings.check(ana, pool, BookingKind.INDIVIDUAL, hours(TEN), List.of(ana)))));
        assertEquals(List.of("attendees[0]:booking.attendee.noUses"), rules(assertThrows(BusinessException.class,
                () -> individual(TEN))));
        List<FacilityDay> days = root.bookings.availability(ana, TEN.toLocalDate());
        FacilityDay poolDay = days.stream().filter(day -> day.facility().getId() == pool).findFirst().orElseThrow();
        FacilityDay courtDay = days.stream().filter(day -> day.facility().getId() == court).findFirst().orElseThrow();
        assertEquals(List.of("booking.attendee.noUses"), codes(poolDay.dayReasons()));
        assertEquals(List.of("booking.attendee.noUses"), codes(hour(poolDay, TEN).asFirst()));
        assertEquals(List.of("booking.attendee.noUses"), codes(hour(poolDay, TEN).afterFirst()));
        assertTrue(courtDay.isBookable(hours(TEN)));
        assertEquals(0, work.forBookings().count());
        assertEquals(other, work.forPasses().findById(other.getId()).orElseThrow());
    }

    @Test
    void spendsOnlyMatchingPassesOldestFirstThenIdSkippingExhaustedAndOtherFacilities() throws BusinessException {
        long court = court(4);
        Pass other = pass(ana, court, 5, LocalDate.of(2010, 1, 1));
        Pass exhausted = pass(ana, 5, LocalDate.of(2015, 1, 1));
        exhausted.setUsesLeft(0);
        work.forPasses().update(exhausted);
        Pass oldest = pass(ana, 5, LocalDate.of(2020, 1, 1));
        oldest.setUsesLeft(1);
        work.forPasses().update(oldest);
        Pass tied = pass(ana, 5, oldest.getPurchasedOn());
        Pass newer = pass(ana, 5, LocalDate.of(2026, 1, 1));
        assertEquals(oldest.getId(), individual(TEN).getAttendees().get(0).getPassId());
        assertEquals(tied.getId(), individual(TEN.plusDays(1)).getAttendees().get(0).getPassId());
        assertEquals(0, work.forPasses().findById(oldest.getId()).orElseThrow().getUsesLeft());
        assertEquals(4, work.forPasses().findById(tied.getId()).orElseThrow().getUsesLeft());
        assertEquals(newer, work.forPasses().findById(newer.getId()).orElseThrow());
        assertEquals(other, work.forPasses().findById(other.getId()).orElseThrow());
    }

    @Test
    void oneGroupAttendeesWrongFacilityPassRefusesWholeBookingAndIdentifiesThemInCalendar() throws BusinessException {
        long court = court(4);
        Pass booker = pass(ana, 5, LocalDate.of(2026, 1, 1));
        Pass attendee = pass(bea, court, 5, LocalDate.of(2026, 1, 1));
        var error = assertThrows(BusinessException.class, () -> root.bookings.book(ana, pool,
                BookingKind.GROUP, hours(TEN), List.of(ana, bea)));
        assertEquals(List.of("attendees[1]:booking.attendee.noUses"), rules(error));
        var day = root.bookings.availability(ana, TEN.toLocalDate(), BookingKind.GROUP, List.of(bea)).get(0);
        assertEquals(List.of(new Reason("booking.attendee.noUses", Optional.of(bea))), day.dayReasons());
        assertFalse(day.isBookable(hours(TEN)));
        assertEquals(0, work.forBookings().count());
        assertEquals(booker, work.forPasses().findById(booker.getId()).orElseThrow());
        assertEquals(attendee, work.forPasses().findById(attendee.getId()).orElseThrow());
    }

    @Test
    void editingAvailabilityCreditsOnlyExistingAttendeesAtTheirOriginalFacility() throws BusinessException {
        long court = court(4);
        for (long member : List.of(ana, bea)) {
            Pass last = pass(member, 5, LocalDate.of(2026, 1, 1));
            last.setUsesLeft(1);
            work.forPasses().update(last);
        }
        Booking booked = root.bookings.book(ana, pool, BookingKind.GROUP, hours(TEN), List.of(ana, bea));
        assertEquals(0, work.forPasses().usesLeftOf(ana, pool));
        var days = root.bookings.availability(ana, TEN.toLocalDate(), BookingKind.GROUP,
                List.of(bea), Optional.of(booked.getId()));
        assertTrue(days.get(0).isBookable(hours(TEN)), "retained attendees already paid");
        assertFalse(days.stream().filter(day -> day.facility().getId() == court).findFirst().orElseThrow().isBookable(hours(TEN)));
        pass(carl, court, 5, LocalDate.of(2026, 1, 1));
        var joining = root.bookings.availability(ana, TEN.toLocalDate(), BookingKind.GROUP,
                List.of(bea, carl), Optional.of(booked.getId())).get(0);
        assertEquals(List.of(new Reason("booking.attendee.noUses", Optional.of(carl))), joining.dayReasons());
        signIn(bea);
        assertFalse(root.bookings.availability(bea, TEN.toLocalDate(), BookingKind.GROUP,
                List.of(ana), Optional.of(booked.getId())).get(0).isBookable(hours(TEN)),
                "another member cannot claim the booker's edit credit");
    }

    @Test
    void balancesAndMemberChoicesAreScopedAndReflectPurchasesAndBookings() throws BusinessException {
        long court = court(4);
        pass(ana,5,LocalDate.of(2026,1,1));
        pass(ana,court,10,LocalDate.of(2026,1,1));
        pass(bea,court,5,LocalDate.of(2026,1,1));
        var listed = root.bookings.listMembers();
        var self = listed.stream().filter(member -> member.memberId()==ana).findFirst().orElseThrow();
        var other = listed.stream().filter(member -> member.memberId()==bea).findFirst().orElseThrow();
        assertEquals(15,self.usesLeft());
        assertEquals(5,self.usesLeftAt(pool));
        assertEquals(10,self.usesLeftAt(court));
        assertEquals(0,other.usesLeftAt(pool));
        assertEquals(5,other.usesLeftAt(court));
        assertEquals(5,root.bookings.usesLeft(ana,pool));
        assertEquals(10,root.bookings.usesLeft(ana,court));
        assertThrows(AccessDeniedException.class,() -> root.bookings.usesLeft(bea,court));
        assertThrows(BusinessException.class,() -> root.bookings.usesLeft(ana,999));
        assertThrows(BusinessException.class,() -> root.bookings.usesLeft(ana,0));
        individual(TEN);
        assertEquals(4,root.bookings.usesLeft(ana,pool));
        assertEquals(10,root.bookings.usesLeft(ana,court));
        var after = root.bookings.listMembers().stream().filter(member -> member.memberId()==ana).findFirst().orElseThrow();
        assertEquals(4,after.usesLeftAt(pool));
        assertEquals(10,after.usesLeftAt(court));
        assertThrows(UnsupportedOperationException.class,() -> after.usesByFacility().put(pool,99));
    }

    private Booking individual(LocalDateTime start) throws BusinessException {
        return root.bookings.book(ana, pool, BookingKind.INDIVIDUAL, hours(start), List.of(ana));
    }

    private Booking individual(long member, long facility, LocalDateTime... starts) throws BusinessException {
        signIn(member);
        return root.bookings.book(member, facility, BookingKind.INDIVIDUAL, hours(starts), List.of(member));
    }

    private long court(int capacity) {
        Facility court = new Facility();
        court.setName("Padel court");
        court.setCapacity(capacity);
        court.setWorkTeamId(work.forWorkTeams().create("Team Court " + capacity));
        return work.forFacilities().add(court).getId();
    }

    private static HourSlot hour(FacilityDay day, LocalDateTime start) {
        return day.hourAt(start).orElseThrow();
    }

    private static List<String> codes(List<Reason> reasons) {
        return reasons.stream().map(Reason::code).toList();
    }

    private void signIn(long memberId) {
        root.session.login(Principal.fromMember(new User(memberId, 1, 0, "m" + memberId, Role.MEMBER), memberId));
    }

    private long member(String nif, String name) {
        return work.forMembers().save(new Member(0, 0, 0, 0, nif, name, "Lopez", name.toLowerCase() + "@example.com",
                "Street 1", "", true, MemberCategory.STANDARD, false)).getId();
    }

    private Pass pass(long memberId, int uses, LocalDate purchasedOn) {
        return pass(memberId, pool, uses, purchasedOn);
    }

    private Pass pass(long memberId, long facilityId, int uses, LocalDate purchasedOn) {
        return work.forPasses().save(new Pass(0, 0, memberId, uses, uses, purchasedOn, null, null, facilityId));
    }

    private static List<String> rules(BusinessException error) {
        return error.validation().orElseThrow().errors().stream()
                .map((ValidationError rule) -> rule.property() + ":" + rule.code()).toList();
    }

}
