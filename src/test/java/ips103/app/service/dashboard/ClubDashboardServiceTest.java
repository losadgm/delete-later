package ips103.app.service.dashboard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Booking;
import ips103.app.domain.entity.BookingAttendee;
import ips103.app.domain.entity.BookingSlot;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.Member;
import ips103.app.domain.entity.Pass;
import ips103.app.domain.entity.Ticket;
import ips103.app.domain.entity.TicketHistoryEntry;
import ips103.app.domain.entity.User.Role;
import ips103.app.domain.entity.User;
import ips103.app.domain.validation.ValidationError;
import ips103.app.domain.value.BookingKind;
import ips103.app.domain.value.BookingStatus;
import ips103.app.domain.value.FacilityType;
import ips103.app.domain.value.MemberCategory;
import ips103.app.domain.value.TicketStatus;
import ips103.app.domain.value.TicketType;
import ips103.app.persistence.memory.InMemoryCommandExecutor;
import ips103.app.persistence.memory.InMemoryUnitOfWork;
import ips103.app.service.auth.session.Principal;
import ips103.app.service.dashboard.ClubDashboardService.ClubMetrics;
import ips103.app.service.exceptions.AccessDeniedException;
import ips103.app.service.exceptions.BusinessException;

/**
 * Tests of the club dashboard through the guard, against the in-memory adapter.
 */
class ClubDashboardServiceTest {
    /** A Monday. */
    private static final LocalDate FIRST = LocalDate.of(2026, 11, 2);
    private static final LocalDate LAST = FIRST.plusDays(6);

    private InMemoryUnitOfWork work;
    private CompositionRoot root;
    private long gym;

    @BeforeEach
    void setUp() {
        work = new InMemoryUnitOfWork();
        root = new CompositionRoot(new InMemoryCommandExecutor(work));
        long team = work.forWorkTeams().create("Team gym");
        gym = work.forFacilities().add(new Facility(0, 0, "Gym", team, 10, "gym", FacilityType.GYM)).getId();
        signIn(Role.ADMIN);
    }

    @Test
    void measuresThePassesSoldWithinTheRangeOnly() throws BusinessException {
        work.forPasses().save(new Pass(0, 0, member(), 10, 10, FIRST, null, null, 1L));
        work.forPasses().save(new Pass(0, 0, member(), 5, 5, LAST, null, null, 1L));
        work.forPasses().save(new Pass(0, 0, member(), 15, 15, LAST.plusDays(1), null, null, 1L));

        ClubMetrics metrics = root.dashboard.metrics(FIRST, LAST);

        assertEquals(7, metrics.passes().perDay().size());
        assertEquals(2, metrics.passes().sold(), "the pass bought after the range is not counted");
        assertEquals(900 + 500, metrics.passes().revenueCents(), "the price of each bundle");
    }

    @Test
    void measuresThePassesSoldForTheFacilitiesOfSomeTypes() throws BusinessException {
        long team = work.forWorkTeams().create("Team pool");
        long pool = work.forFacilities().add(new Facility(0, 0, "Pool", team, 25, "pool", FacilityType.POOL))
                .getId();
        work.forPasses().save(new Pass(0, 0, member(), 10, 10, FIRST, null, null, gym));
        work.forPasses().save(new Pass(0, 0, member(), 5, 5, FIRST, null, null, pool));

        ClubMetrics metrics = root.dashboard.metrics(FIRST, LAST);

        assertEquals(900, metrics.passesOf(Set.of(FacilityType.GYM)).revenueCents());
        assertEquals(900 + 500, metrics.passesOf(Set.of(FacilityType.GYM, FacilityType.POOL)).revenueCents());
        assertEquals(0, metrics.passesOf(Set.of()).sold());
        assertEquals(7, metrics.passesOf(Set.of()).perDay().size(), "every day of the range, sold or not");
    }

    @Test
    void measuresTheUseOfTheActiveBookingsWithinTheRange() throws BusinessException {
        long ana = member();
        work.forMembers().deactivate(member());
        book(BookingStatus.ACTIVE, FIRST.atTime(10, 0), ana);
        book(BookingStatus.CANCELLED, FIRST.atTime(12, 0), ana);
        book(BookingStatus.ACTIVE, LAST.plusDays(1).atTime(10, 0), ana);

        ClubMetrics metrics = root.dashboard.metrics(FIRST, LAST);

        assertEquals(1, metrics.facilities().get(0).bookedHours(), "cancelled and later bookings are left out");
        assertEquals(72, metrics.facilities().get(0).openHours());
        assertEquals(1, metrics.members().usesSpent());
        assertEquals(1, metrics.members().activeMembers());
    }

    @Test
    void countsTheTicketsClosedWithinTheRangeByTheirHistory() throws BusinessException {
        ticket(FIRST.minusDays(3), TicketStatus.CLOSED, Optional.of(FIRST.atTime(9, 0)));
        ticket(FIRST, TicketStatus.CLOSED, Optional.of(LAST.plusDays(1).atTime(9, 0)));
        ticket(FIRST.plusDays(1), TicketStatus.ASSIGNED, Optional.empty());

        ClubMetrics metrics = root.dashboard.metrics(FIRST, LAST);

        assertEquals(2, metrics.tickets().opened(), "the one opened before the range is not counted");
        assertEquals(1, metrics.tickets().closed(), "the one closed after the range is not counted");
        assertEquals(1, metrics.tickets().unresolved());
        assertEquals(2, metrics.tickets().unresolvedAtEnd(),
                "at the end of the range the assigned one and the one closed after it were still waiting");
    }

    @Test
    void refusesARangeThatEndsBeforeItStarts() {
        assertEquals(List.of("dashboard.range.order"), codesOf(() -> root.dashboard.metrics(LAST, FIRST)));
    }

    @Test
    void refusesARangeLongerThanAYear() throws BusinessException {
        assertEquals(366, root.dashboard.metrics(FIRST, FIRST.plusDays(365)).passes().perDay().size());
        assertEquals(List.of("dashboard.range.tooLong"),
                codesOf(() -> root.dashboard.metrics(FIRST, FIRST.plusDays(366))));
    }

    @Test
    void keepsTheMetricsForTheAdministrator() {
        signIn(Role.OPERATOR);

        AccessDeniedException denied = assertThrows(AccessDeniedException.class,
                () -> root.dashboard.metrics(FIRST, LAST));
        assertEquals(AccessDeniedException.Reason.NOT_GRANTED, denied.reason());
    }

    private void signIn(Role role) {
        root.session.login(Principal.fromEmployee(new User(1, 1, 0, "user", role), 1));
    }

    private long member() {
        long next = work.forMembers().findAll().size() + 1;
        return work.forMembers().save(new Member(0, 0, 0, 0, "1234567" + next + "Z", "Member" + next, "Lopez",
                "member" + next + "@example.com", "Street 1", "", true, MemberCategory.STANDARD, false)).getId();
    }

    private void book(BookingStatus status, LocalDateTime start, long attendee) {
        work.forBookings().save(new Booking(0, 0, gym, attendee, BookingKind.INDIVIDUAL, status, start, start,
                new ArrayList<>(List.of(new BookingAttendee(0, 0, 0, attendee, 0))),
                new ArrayList<>(List.of(new BookingSlot(0, 0, 0, start, start.plusHours(1))))));
    }

    /** A ticket opened on a day, and closed at a moment when there is one. */
    private void ticket(LocalDate openedOn, TicketStatus status, Optional<LocalDateTime> closedAt) {
        LocalDateTime opened = openedOn.atTime(8, 0);
        Ticket ticket = work.forTickets().save(new Ticket(0, 0, gym, TicketType.INSTALLATIONS, "The door sticks.",
                status, 1, status == TicketStatus.OPEN ? null : 1L, openedOn, opened, opened));
        closedAt.ifPresent(moment -> work.forTickets().addHistoryEntry(new TicketHistoryEntry(0, ticket.getId(), 1L,
                "status", TicketStatus.ASSIGNED.name(), TicketStatus.CLOSED.name(), moment)));
    }

    private static List<String> codesOf(Executable call) {
        BusinessException error = assertThrows(BusinessException.class, call);
        return error.validation().orElseThrow().errors().stream().map(ValidationError::code).toList();
    }
}
