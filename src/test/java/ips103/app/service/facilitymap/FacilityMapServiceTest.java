package ips103.app.service.facilitymap;

import ips103.app.domain.value.MemberCategory;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.LongStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Booking;
import ips103.app.domain.entity.BookingAttendee;
import ips103.app.domain.entity.BookingSlot;
import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.Pass;
import ips103.app.domain.entity.Member;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.entity.Ticket;
import ips103.app.domain.entity.User;
import ips103.app.domain.entity.User.Role;
import ips103.app.domain.entity.WorkPeriod;
import ips103.app.domain.value.BookingKind;
import ips103.app.domain.value.BookingStatus;
import ips103.app.domain.value.FacilityType;
import ips103.app.domain.value.TicketStatus;
import ips103.app.domain.value.TicketType;
import ips103.app.domain.value.WorkdayType;
import ips103.app.persistence.memory.InMemoryCommandExecutor;
import ips103.app.persistence.memory.InMemoryUnitOfWork;
import ips103.app.service.auth.session.Principal;
import ips103.app.service.exceptions.AccessDeniedException;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.facilitymap.FacilityMapService.FacilityTicket;
import ips103.app.service.facilitymap.FacilityMapService.FacilityStaffing;
import ips103.app.service.facilitymap.FacilityMapService.FacilityStatus;
import ips103.app.service.facilitymap.FacilityMapService.StaffMember;
import ips103.app.service.facilitymap.FacilityMapService.TeamInfo;

/**
 * Tests of the club map use cases through the guard, against the in-memory adapter.
 */
class FacilityMapServiceTest {
    private static final LocalDateTime TEN = LocalDateTime.of(2026, 11, 3, 10, 0);

    private InMemoryUnitOfWork work;
    private CompositionRoot root;
    private long court;

    @BeforeEach
    void setUp() {
        work = new InMemoryUnitOfWork();
        root = new CompositionRoot(new InMemoryCommandExecutor(work));
        court = facility("padel-court", "Padel court", FacilityType.COURT, 4);
        // Half past ten: the hour under way is ten, the first that can be booked eleven.
        at(TEN.plusMinutes(30));
        signIn(Role.MEMBER);
    }

    @Test
    void tellsWhetherTheClubIsOpenInTheHourUnderWayAndWhy() throws BusinessException {
        assertTrue(status().open(), "half past ten");
        assertEquals(List.of(), status().closedReasons());

        at(TEN.withHour(7).withMinute(30));
        assertFalse(status().open());
        assertEquals(List.of("booking.time.closed"), status().closedReasons(), "before eight");
        assertEquals(Optional.of(TEN.withHour(8)), status().bookableFrom(), "closed now, bookable from eight");

        at(TEN.withHour(19).withMinute(20));
        assertTrue(status().open(), "open until eight");
        assertEquals(Optional.empty(), status().bookableFrom(), "but no hour is left to book today");
        assertEquals(List.of("booking.time.closed"), status().reasons());

        at(LocalDateTime.of(2026, 11, 8, 11, 0));
        assertFalse(status().open());
        assertEquals(List.of("booking.time.closedDay"), status().closedReasons(), "a Sunday");
        assertEquals(List.of("booking.time.closedDay"), status().reasons());
        assertEquals(LocalTime.of(8, 0), status().opens());
        assertEquals(LocalTime.of(20, 0), status().closes());
    }

    @Test
    void saysEveryReasonWhenNoHourCanBeBookedToday() throws BusinessException {
        for (int hour = 11; hour < 20; hour++)
            book(BookingKind.GROUP, TEN.withHour(hour), 1);

        assertFalse(status().bookableToday());
        assertEquals(List.of("booking.facility.taken"), status().reasons(), "the first hour to come is a group's");
    }

    @Test
    void judgesAMemberByTheirOwnRulesToo() throws BusinessException {
        long ana = member("12345678Z", "Ana");
        work.forPasses().save(new Pass(0, 0, ana, 5, 5, TEN.toLocalDate().minusMonths(1), null, null, 1L));
        // A booking of Ana tomorrow at eight: no booking of hers may start in the 24
        // hours before it, so nothing left of today.
        LocalDateTime tomorrow = TEN.plusDays(1).withHour(8);
        work.forBookings().save(new Booking(0, 0, court, ana, BookingKind.INDIVIDUAL, BookingStatus.ACTIVE, TEN, TEN,
                new ArrayList<>(List.of(new BookingAttendee(0, 0, 0, ana, 0))),
                new ArrayList<>(List.of(new BookingSlot(0, 0, 0, tomorrow, tomorrow.plusHours(1))))));
        root.session.login(Principal.fromMember(new User(ana, 1, 0, "ana", Role.MEMBER), ana));

        FacilityStatus forAna = root.facilityMap.statusesOf(ana).get(0);
        FacilityStatus forTheClub = root.facilityMap.statuses().get(0);

        assertEquals(List.of("booking.attendee.tooClose"), forAna.reasons());
        assertTrue(forTheClub.bookableToday(), "the club has room: only Ana cannot");
    }

    @Test
    void refusesTheMapWithoutASession() {
        root.session.logout();

        AccessDeniedException denied = assertThrows(AccessDeniedException.class, () -> root.facilityMap.statuses());
        assertEquals(AccessDeniedException.Reason.NO_SESSION, denied.reason());
    }

    @Test
    void listsTheTicketsThatAreNotClosedToTheStaff() throws BusinessException {
        signIn(Role.OPERATOR);
        long open = ticket(TicketStatus.OPEN, "The net is torn.");
        long assigned = ticket(TicketStatus.ASSIGNED, "The lights flicker.");
        long pending = ticket(TicketStatus.PENDING_RESPONSE, "Who has the key?");
        ticket(TicketStatus.CLOSED, "Fixed long ago.");

        List<FacilityTicket> tickets = root.facilityMap.tickets();

        assertEquals(List.of(open, assigned, pending), tickets.stream().map(FacilityTicket::ticketId).toList());
        assertEquals(court, tickets.get(0).facilityId());
        assertEquals("The net is torn.", tickets.get(0).description());
        assertEquals(TicketType.INSTALLATIONS, tickets.get(0).type());
    }

    @Test
    void tellsTheTeamOfAFacilityAndWhoWorksNow() throws BusinessException {
        signIn(Role.ADMIN);
        long team = team("Team Courts");
        long alex = employee("Alex", team, LocalTime.of(8, 0), LocalTime.of(12, 0));
        long sam = employee("Sam", team, LocalTime.of(12, 0), LocalTime.of(20, 0));
        Ticket held = new Ticket(0, 0, court, TicketType.INSTALLATIONS, "The net is torn.", TicketStatus.ASSIGNED, alex,
                sam, TEN.toLocalDate(), TEN, TEN);
        work.forTickets().save(held);

        TeamInfo info = staffingOf(court).team().orElseThrow();

        assertEquals("Team Courts", info.name());
        assertEquals(List.of(alex, sam), info.members().stream().map(StaffMember::employeeId).toList());
        assertEquals(List.of(true, false), info.members().stream().map(StaffMember::onDutyNow).toList(),
                "at half past ten only the morning works");
        assertEquals(List.of(0, 1), info.members().stream().map(StaffMember::unclosedTickets).toList());
        assertEquals("Alex Smith", info.members().get(0).fullName());
        assertEquals("Alex@example.com", info.members().get(0).email());

        at(TEN.withHour(12));
        assertEquals(List.of(false, true), staffingOf(court).team().orElseThrow().members().stream()
                .map(StaffMember::onDutyNow).toList(), "a stretch ends when the next one starts");
    }

    @Test
    void neverOffersAFacilityThatNoTeamLooksAfter() throws BusinessException {
        long hall = unstaffed("hall", "Hall");

        FacilityStatus status = statusOf(hall);
        assertFalse(status.staffed());
        assertTrue(status.open(), "it is open as the club is");
        assertFalse(status.bookableToday(), "but nobody can book it");
        assertEquals(List.of("booking.facility.unstaffed"), status.reasons());
        assertTrue(status().staffed());
    }

    @Test
    void keepsTheStaffAllocationForTheAdministrator() {
        signIn(Role.OPERATOR);

        AccessDeniedException denied = assertThrows(AccessDeniedException.class, () -> root.facilityMap.staffing());
        assertEquals(AccessDeniedException.Reason.NOT_GRANTED, denied.reason());
    }

    private FacilityStaffing staffingOf(long facilityId) throws BusinessException {
        return root.facilityMap.staffing().stream().filter(staffing -> staffing.facilityId() == facilityId)
                .findFirst().orElseThrow();
    }

    /** Creates a team that covers the court. */
    private long team(String name) {
        long team = work.forWorkTeams().create(name);
        Facility facility = work.forFacilities().findById(court).orElseThrow();
        facility.setWorkTeamId(team);
        work.forFacilities().updateTeam(facility);
        return team;
    }

    /** Creates an active employee of a team who works every weekday between two times. */
    private long employee(String name, long team, LocalTime start, LocalTime end) {
        Schedule schedule = new Schedule();
        schedule.setWorkdayType(WorkdayType.FULL_TIME);
        schedule.setPeriods(new ArrayList<>());
        for (DayOfWeek day : List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY,
                DayOfWeek.FRIDAY))
            schedule.getPeriods().add(new WorkPeriod(0, 0, 0, day, start, end));
        work.forSchedules().save(schedule);
        Employee employee = new Employee();
        employee.setName(name);
        employee.setSurname("Smith");
        employee.setNif(name + "-NIF");
        employee.setEmail(name + "@example.com");
        employee.setAddressLine1("Street 1");
        employee.setScheduleId(schedule.getId());
        employee.setWorkTeamId(team);
        employee.setActive(true);
        return work.forEmployees().save(employee).getId();
    }

    private long member(String nif, String name) {
        return work.forMembers().save(new Member(0, 0, 0, 0, nif, name, "Lopez", name.toLowerCase() + "@example.com",
                "Street 1", "", true, MemberCategory.STANDARD, false)).getId();
    }

    private long ticket(TicketStatus status, String description) {
        LocalDateTime when = TEN.plusMinutes(work.forTickets().count());
        Ticket ticket = new Ticket(0, 0, court, TicketType.INSTALLATIONS, description, status, 1,
                status == TicketStatus.OPEN ? null : 1L, when.toLocalDate(), when, when);
        return work.forTickets().save(ticket).getId();
    }

    private FacilityStatus status() throws BusinessException {
        return statusOf(court);
    }

    private FacilityStatus statusOf(long facilityId) throws BusinessException {
        return root.facilityMap.statuses().stream().filter(status -> status.facilityId() == facilityId).findFirst()
                .orElseThrow();
    }

    private void at(LocalDateTime moment) {
        root.clock.set(moment, ZoneOffset.UTC);
    }

    private void signIn(Role role) {
        User user = new User(1, 1, 0, "user", role);
        root.session.login(role == Role.MEMBER ? Principal.fromMember(user, 1) : Principal.fromEmployee(user, 1));
    }

    /** Creates a facility that a team of its own looks after, so it can be booked. */
    private long facility(String code, String name, FacilityType type, Integer capacity) {
        long team = work.forWorkTeams().create("Team " + code);
        return work.forFacilities().add(new Facility(0, 0, name, team, capacity, code, type)).getId();
    }

    /** Creates a facility that no team looks after. */
    private long unstaffed(String code, String name) {
        return work.forFacilities().add(new Facility(0, 0, name, null, 10, code, FacilityType.OTHER)).getId();
    }

    private void book(BookingKind kind, LocalDateTime start, int attendees) {
        book(court, kind, start, attendees);
    }

    private void book(long facilityId, BookingKind kind, LocalDateTime start, int attendees) {
        for (int index = 0; index < (kind == BookingKind.GROUP ? 1 : attendees); index++) {
            List<BookingAttendee> people = new ArrayList<>(LongStream.rangeClosed(1, kind == BookingKind.GROUP
                    ? attendees : 1).mapToObj(id -> new BookingAttendee(0, 0, 0, 100 + id, 0)).toList());
            work.forBookings().save(new Booking(0, 0, facilityId, 100, kind, BookingStatus.ACTIVE, start, start,
                    people, new ArrayList<>(List.of(new BookingSlot(0, 0, 0, start, start.plusHours(1))))));
        }
    }
}
