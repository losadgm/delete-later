package ips103.app.service.booking.change;

import ips103.app.domain.value.MemberCategory;
import static ips103.app.domain.validation.booking.TestSlots.hours;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Booking;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.Member;
import ips103.app.domain.entity.Pass;
import ips103.app.domain.entity.User;
import ips103.app.domain.entity.User.Role;
import ips103.app.domain.value.BookingKind;
import ips103.app.domain.value.BookingStatus;
import ips103.app.persistence.memory.InMemoryCommandExecutor;
import ips103.app.persistence.memory.InMemoryUnitOfWork;
import ips103.app.service.auth.session.Principal;
import ips103.app.service.booking.change.impl.BookingChangeServiceImpl;
import ips103.app.service.exceptions.AccessDeniedException;
import ips103.app.service.exceptions.BusinessException;

/**
 * Tests of cancelling a booking and changing who attends it.
 */
class BookingChangeServiceTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 2, 9, 0);
    private static final LocalDateTime TEN = LocalDateTime.of(2026, 11, 3, 10, 0);

    private InMemoryUnitOfWork work;
    private CompositionRoot root;
    private long pool;
    private long ana;
    private long bea;
    private long carl;
    /**
     * The changes run without the guard: they are switched off this sprint, and these
     * tests keep their logic checked for when they are back.
     */
    private BookingChangeService changes;

    @BeforeEach
    void setUp() {
        work = new InMemoryUnitOfWork();
        root = new CompositionRoot(new InMemoryCommandExecutor(work));
        root.clock.set(NOW, ZoneOffset.UTC);
        changes = new BookingChangeServiceImpl(new InMemoryCommandExecutor(work), root.clock);
        Facility facility = new Facility();
        facility.setName("Pool");
        // A facility no team covers cannot be booked.
        facility.setWorkTeamId(work.forWorkTeams().create("Team Pool"));
        pool = work.forFacilities().add(facility).getId();
        ana = member("12345678Z", "Ana");
        bea = member("11111111H", "Bea");
        carl = member("22222222J", "Carl");
        for (long member : List.of(ana, bea, carl))
            work.forPasses().save(new Pass(0, 0, member, 5, 5, LocalDate.of(2026, 1, 1), null, null, pool));
        signIn(ana);
    }

    @Test
    void deniesCancellingAndChangingAttendeesWhileTheyAreSwitchedOff() throws BusinessException {
        Booking booking = group(ana, bea);

        assertEquals(AccessDeniedException.Reason.NOT_GRANTED, assertThrows(AccessDeniedException.class,
                () -> root.bookingChanges.cancel(ana, booking.getId(), booking.getVersion())).reason());
        assertEquals(AccessDeniedException.Reason.NOT_GRANTED, assertThrows(AccessDeniedException.class,
                () -> root.bookingChanges.changeAttendees(ana, booking.getId(), booking.getVersion(),
                        List.of(ana, carl))).reason());
        assertEquals(BookingStatus.ACTIVE, work.forBookings().findById(booking.getId()).orElseThrow().getStatus());
    }

    @Test
    void cancelsABookingAndGivesEveryAttendeeTheirUseBack() throws BusinessException {
        Booking booking = group(ana, bea);

        Booking cancelled = changes.cancel(ana, booking.getId(), booking.getVersion());

        assertEquals(BookingStatus.CANCELLED, cancelled.getStatus());
        assertEquals(NOW, cancelled.getUpdatedAt(), "the cancellation is its last change");
        assertEquals(5, work.forPasses().usesLeftOf(ana));
        assertEquals(5, work.forPasses().usesLeftOf(bea));
        assertTrue(root.bookings.availability(ana, TEN.toLocalDate()).get(0).isBookable(hours(TEN)),
                "the facility is free again at 10:00");
    }

    @Test
    void movesTheUsesOfWhoeverLeavesOrJoinsAGroup() throws BusinessException {
        Booking booking = group(ana, bea);

        Booking changed = changes.changeAttendees(ana, booking.getId(), booking.getVersion(),
                List.of(ana, carl));

        assertEquals(List.of(ana, carl), changed.attendeeIds());
        assertEquals(4, work.forPasses().usesLeftOf(ana), "who stays keeps their use spent");
        assertEquals(5, work.forPasses().usesLeftOf(bea), "who leaves gets it back");
        assertEquals(4, work.forPasses().usesLeftOf(carl), "who joins pays");
    }

    @Test
    void refusesToAddToAGroupAMemberWhoHasAnotherBookingLessThan24HoursAway() throws BusinessException {
        Booking booking = group(ana, bea);
        signIn(carl);
        root.bookings.book(carl, pool, BookingKind.INDIVIDUAL, hours(TEN.plusHours(23)), List.of(carl));
        signIn(ana);

        assertEquals("booking.attendee.tooClose", code(assertThrows(BusinessException.class,
                () -> changes.changeAttendees(ana, booking.getId(), booking.getVersion(),
                        List.of(ana, bea, carl)))));
        assertEquals(List.of(ana, bea), work.forBookings().findById(booking.getId()).orElseThrow().attendeeIds());
        assertEquals(4, work.forPasses().usesLeftOf(carl), "carl only paid for his own booking");
    }

    @Test
    void wrongFacilityJoiningPassDoesNotRefundLeaversOrChangeTheBooking() throws BusinessException {
        Booking booking = group(ana, bea);
        Pass carlPool = work.forPasses().findWithUsesOf(carl, pool).get(0);
        carlPool.setUsesLeft(0);
        work.forPasses().update(carlPool);
        long gym = gym();
        Pass carlGym = work.forPasses().save(new Pass(0, 0, carl, 5, 5,
                LocalDate.of(2020, 1, 1), null, null, gym));
        var before = work.forBookings().findById(booking.getId()).orElseThrow();
        var anaPasses = work.forPasses().findAllOf(ana);
        var beaPasses = work.forPasses().findAllOf(bea);

        assertEquals("booking.attendee.noUses", code(assertThrows(BusinessException.class,
                () -> changes.changeAttendees(ana, booking.getId(), booking.getVersion(), List.of(ana, carl)))));
        assertEquals(before, work.forBookings().findById(booking.getId()).orElseThrow());
        assertEquals(anaPasses, work.forPasses().findAllOf(ana));
        assertEquals(beaPasses, work.forPasses().findAllOf(bea));
        assertEquals(carlGym, work.forPasses().findById(carlGym.getId()).orElseThrow());
    }

    @Test
    void replacementsChargeMatchingPassAndRefundExactOriginalWithoutRechargingRetainedAttendees() throws BusinessException {
        Pass anaPool = work.forPasses().findWithUsesOf(ana, pool).get(0);
        anaPool.setUsesLeft(1);
        work.forPasses().update(anaPool);
        Booking booking = group(ana, bea);
        long originalBeaPass = booking.getAttendees().stream().filter(attendee -> attendee.getMemberId() == bea)
                .findFirst().orElseThrow().getPassId();
        long gym = gym();
        Pass carlGym = work.forPasses().save(new Pass(0, 0, carl, 5, 5, LocalDate.of(2010, 1, 1), null, null, gym));
        Pass beaGym = work.forPasses().save(new Pass(0, 0, bea, 5, 5, LocalDate.of(2010, 1, 1), null, null, gym));
        Pass anotherBeaPool = work.forPasses().save(new Pass(0, 0, bea, 5, 0, LocalDate.of(2010, 1, 1), null, null, pool));

        Booking changed = changes.changeAttendees(ana, booking.getId(), booking.getVersion(), List.of(ana, carl));
        assertEquals(0, work.forPasses().findById(anaPool.getId()).orElseThrow().getUsesLeft());
        assertEquals(5, work.forPasses().findById(originalBeaPass).orElseThrow().getUsesLeft());
        assertEquals(anotherBeaPool, work.forPasses().findById(anotherBeaPool.getId()).orElseThrow());
        var carlAttendee = changed.getAttendees().stream().filter(attendee -> attendee.getMemberId() == carl).findFirst().orElseThrow();
        assertEquals(pool, work.forPasses().findById(carlAttendee.getPassId()).orElseThrow().getFacilityId());
        assertEquals(4, work.forPasses().usesLeftOf(carl, pool));
        assertEquals(carlGym, work.forPasses().findById(carlGym.getId()).orElseThrow());
        assertEquals(beaGym, work.forPasses().findById(beaGym.getId()).orElseThrow());
        changes.cancel(ana, changed.getId(), changed.getVersion());
        assertEquals(1, work.forPasses().findById(anaPool.getId()).orElseThrow().getUsesLeft());
        assertEquals(5, work.forPasses().usesLeftOf(carl, pool));
        assertEquals(carlGym, work.forPasses().findById(carlGym.getId()).orElseThrow());
    }

    private long gym() {
        var facility = new Facility();
        facility.setName("Gym");
        facility.setWorkTeamId(work.forWorkTeams().create("Gym team"));
        return work.forFacilities().add(facility).getId();
    }

    private Booking group(Long... attendees) throws BusinessException {
        return root.bookings.book(ana, pool, BookingKind.GROUP, hours(TEN), List.of(attendees));
    }

    private void signIn(long memberId) {
        root.session.login(Principal.fromMember(new User(memberId, 1, 0, "m" + memberId, Role.MEMBER), memberId));
    }

    private long member(String nif, String name) {
        return work.forMembers().save(new Member(0, 0, 0, 0, nif, name, "Lopez", name.toLowerCase() + "@example.com",
                "Street 1", "", true, MemberCategory.STANDARD, false)).getId();
    }

    private static String code(BusinessException error) {
        return error.validation().orElseThrow().errors().get(0).code();
    }

}
