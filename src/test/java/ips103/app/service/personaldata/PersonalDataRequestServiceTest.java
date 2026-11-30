package ips103.app.service.personaldata;

import static ips103.app.domain.validation.booking.TestSlots.hours;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Booking;
import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.Member;
import ips103.app.domain.entity.Pass;
import ips103.app.domain.entity.Person;
import ips103.app.domain.entity.PersonalDataRequest;
import ips103.app.domain.entity.User;
import ips103.app.domain.entity.User.Role;
import ips103.app.domain.validation.ValidationError;
import ips103.app.domain.value.BookingCriteria;
import ips103.app.domain.value.BookingKind;
import ips103.app.domain.value.BookingStatus;
import ips103.app.domain.value.MemberCategory;
import ips103.app.domain.value.PersonalDataRequestStatus;
import ips103.app.domain.value.PersonalDataRight;
import ips103.app.persistence.memory.InMemoryCommandExecutor;
import ips103.app.persistence.memory.InMemoryUnitOfWork;
import ips103.app.service.booking.BookingService.Attendee;
import ips103.app.service.exceptions.AccessDeniedException;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.personaldata.PersonalDataRequestService.LoggedRequest;
import ips103.app.service.personaldata.PersonalDataRequestService.PendingRequest;
import ips103.app.service.personaldata.PersonalDataService.Correction;

/**
 * Tests of how the administrator handles the requests people make about their data.
 */
class PersonalDataRequestServiceTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 2, 9, 0);
    private static final LocalDateTime TEN = LocalDateTime.of(2026, 11, 3, 10, 0);

    private InMemoryUnitOfWork work;
    private CompositionRoot root;
    private long pool;
    private Member ana;
    private Member bea;
    private User anaAccount;
    private User beaAccount;
    private User admin;

    @BeforeEach
    void setUp() throws BusinessException {
        work = new InMemoryUnitOfWork();
        root = new CompositionRoot(new InMemoryCommandExecutor(work));
        root.clock.set(NOW, ZoneOffset.UTC);
        Facility facility = new Facility();
        facility.setName("Pool");
        facility.setWorkTeamId(work.forWorkTeams().create("Team Pool"));
        pool = work.forFacilities().add(facility).getId();
        ana = member("12345678Z", "Ana");
        bea = member("11111111H", "Bea");
        for (Member member : List.of(ana, bea))
            work.forPasses().save(new Pass(0, 0, member.getId(), 5, 5, LocalDate.of(2026, 1, 1), null, null, pool));
        anaAccount = work.forUsers().save(new User(0, 0, ana.getPersonId(), "ana", Role.MEMBER));
        beaAccount = work.forUsers().save(new User(0, 0, bea.getPersonId(), "bea", Role.MEMBER));
        Employee boss = work.forEmployees().save(employee("33333333P", "Boss"));
        admin = work.forUsers().save(new User(0, 0, boss.getPersonId(), "boss", Role.ADMIN));
    }

    @Test
    void carriesOutAnErasureCancellingWhatTheMemberBookedAndClosingTheirAccount() throws BusinessException {
        signIn(anaAccount);
        Booking booking = root.bookings.book(ana.getId(), pool, BookingKind.GROUP, hours(TEN),
                List.of(ana.getId(), bea.getId()));
        long request = asked(anaAccount);

        root.personalDataRequests.carryOutErasure(request);

        Person erased = work.forPeople().findById(ana.getPersonId()).orElseThrow();
        assertTrue(erased.isErased());
        assertEquals(List.of("", "", "", "", ""), List.of(erased.getName(), erased.getSurname(), erased.getEmail(),
                erased.getAddressLine1(), erased.getAddressLine2()));
        assertTrue(work.forUsers().findByPersonId(ana.getPersonId()).isEmpty(), "the account is gone");
        assertFalse(work.forMembers().findById(ana.getId()).orElseThrow().isActive());
        assertEquals(BookingStatus.CANCELLED, work.forBookings().findById(booking.getId()).orElseThrow().getStatus());
        assertEquals(5, work.forPasses().usesLeftOf(bea.getId()), "Bea gets her use back");
        PersonalDataRequest done = work.forPersonalDataRequests().findById(request).orElseThrow();
        assertEquals(PersonalDataRequestStatus.DONE, done.getStatus());
        assertEquals(Optional.of(admin.getPersonId()), Optional.ofNullable(done.getResolvedBy()));
        assertEquals(NOW, done.getResolvedAt());
        assertTrue(root.personalDataRequests.pending().isEmpty());
    }

    @Test
    void leavesAGroupSomeoneElseBookedWhenItKeepsItsMinimum() throws BusinessException {
        Member carl = member("22222222J", "Carl");
        work.forPasses().save(new Pass(0, 0, carl.getId(), 5, 5, LocalDate.of(2026, 1, 1), null, null, pool));
        Booking booking = bookAs(beaAccount, List.of(bea.getId(), ana.getId(), carl.getId()));

        root.personalDataRequests.carryOutErasure(asked(anaAccount));

        Booking kept = work.forBookings().findById(booking.getId()).orElseThrow();
        assertEquals(BookingStatus.ACTIVE, kept.getStatus());
        assertEquals(List.of(bea.getId(), carl.getId()), kept.attendeeIds());
    }

    @Test
    void staysInAGroupThatWouldDropBelowItsMinimum() throws BusinessException {
        Booking booking = bookAs(beaAccount, List.of(bea.getId(), ana.getId()));

        root.personalDataRequests.carryOutErasure(asked(anaAccount));

        Booking kept = work.forBookings().findById(booking.getId()).orElseThrow();
        assertEquals(BookingStatus.ACTIVE, kept.getStatus(), "Bea keeps her booking");
        assertEquals(List.of(bea.getId(), ana.getId()), kept.attendeeIds(), "an anonymous place keeps the group");
        signIn(beaAccount);
        List<Attendee> attendees = root.bookings.pageOfMyBookings(bea.getId(), new BookingCriteria(), 0, 10)
                .getContent().get(0).attendees();
        assertEquals(List.of(false, true), attendees.stream().map(Attendee::erased).toList(),
                "Bea sees a deleted person, not who it was");
    }

    @Test
    void keepsTheBookingsThatAlreadyTookPlace() throws BusinessException {
        signIn(anaAccount);
        Booking booking = root.bookings.book(ana.getId(), pool, BookingKind.INDIVIDUAL, hours(TEN),
                List.of(ana.getId()));
        long request = asked(anaAccount);
        root.clock.set(TEN.plusHours(2), ZoneOffset.UTC);

        root.personalDataRequests.carryOutErasure(request);

        assertEquals(BookingStatus.ACTIVE, work.forBookings().findById(booking.getId()).orElseThrow().getStatus());
    }

    @Test
    void waitsForSomeoneWhoStillWorksAtTheClubToBeDeregisteredAndErasesNothing() throws BusinessException {
        long request = asked(anaAccount);
        work.forEmployees().save(employeeOf(ana));

        assertEquals(List.of("personaldata.erase.activeEmployee"),
                root.personalDataRequests.pending().get(0).cannotCarryOut());
        BusinessException refused = assertThrows(BusinessException.class,
                () -> root.personalDataRequests.carryOutErasure(request));

        assertEquals(List.of("personaldata.erase.activeEmployee"), codesOf(refused));
        assertFalse(work.forPeople().findById(ana.getPersonId()).orElseThrow().isErased());
        assertTrue(work.forUsers().findByPersonId(ana.getPersonId()).isPresent());
        assertTrue(work.forPersonalDataRequests().findById(request).orElseThrow().isPending());
    }

    @Test
    void carriesOutAnErasureOnlyOnce() throws BusinessException {
        long request = asked(anaAccount);
        root.personalDataRequests.carryOutErasure(request);

        BusinessException refused = assertThrows(BusinessException.class,
                () -> root.personalDataRequests.carryOutErasure(request));

        assertEquals(List.of("personaldata.request.resolved"), codesOf(refused));
    }

    @Test
    void registersTheErasureOfSomeoneWithoutAnAccountByTheirNif() throws BusinessException {
        Member carl = member("22222222J", "Carl");
        signIn(admin);

        PersonalDataRequest request = root.personalDataRequests.registerErasure(" 22222222J ");

        assertEquals(carl.getPersonId(), request.getPersonId());
        assertEquals(admin.getPersonId(), request.getActedBy(), "the administrator acted on their behalf");
        PendingRequest pending = root.personalDataRequests.pending().get(0);
        assertEquals(Optional.empty(), pending.username());
        assertEquals(List.of(), pending.cannotCarryOut());
        root.personalDataRequests.carryOutErasure(request.getId());
        assertTrue(work.forPeople().findById(carl.getPersonId()).orElseThrow().isErased());
    }

    @Test
    void refusesANifNobodyHasAndRecordsNothing() throws BusinessException {
        signIn(admin);

        BusinessException refused = assertThrows(BusinessException.class,
                () -> root.personalDataRequests.registerErasure("44444444A"));

        assertEquals(List.of("personaldata.person.notFound"), codesOf(refused));
        assertTrue(work.forPersonalDataRequests().findPending().isEmpty());
    }

    @Test
    void downloadsTheDataOfSomeoneWithoutAnAccountOnTheirBehalf() throws Exception {
        Member carl = member("22222222J", "Carl");
        signIn(admin);

        byte[] zip = root.personalDataRequests.exportFor(" 22222222J ");

        assertTrue(profileIn(zip).contains("\"22222222J\";\"Carl\""), profileIn(zip));
        List<PersonalDataRequest> log = work.forPersonalDataRequests().findAll();
        assertEquals(1, log.size());
        assertEquals(carl.getPersonId(), log.get(0).getPersonId());
        assertEquals(PersonalDataRight.EXPORT, log.get(0).getKind());
        assertEquals(admin.getPersonId(), log.get(0).getActedBy(), "the administrator acted on their behalf");
    }

    @Test
    void downloadsTheDataOfNobodyForANifNobodyHas() throws BusinessException {
        signIn(admin);

        BusinessException refused = assertThrows(BusinessException.class,
                () -> root.personalDataRequests.exportFor("44444444A"));

        assertEquals(List.of("personaldata.person.notFound"), codesOf(refused));
        assertTrue(work.forPersonalDataRequests().findAll().isEmpty());
    }

    @Test
    void letsOnlyTheAdministratorDownloadTheDataOfSomeoneElse() throws BusinessException {
        signIn(anaAccount);

        assertEquals(AccessDeniedException.Reason.NOT_GRANTED, assertThrows(AccessDeniedException.class,
                () -> root.personalDataRequests.exportFor(bea.getNif())).reason());
        assertTrue(work.forPersonalDataRequests().findAll().isEmpty());
    }

    @Test
    void refusesToRegisterAnErasureAlreadyAskedFor() throws BusinessException {
        asked(anaAccount);

        BusinessException refused = assertThrows(BusinessException.class,
                () -> root.personalDataRequests.registerErasure(ana.getNif()));

        assertEquals(List.of("personaldata.erase.alreadyRequested"), codesOf(refused));
        assertEquals(1, work.forPersonalDataRequests().findPending().size());
    }

    @Test
    void listsThePendingRequestsTheOldestFirstWithWhoAskedForThem() throws BusinessException {
        asked(anaAccount);
        root.clock.set(NOW.plusHours(1), ZoneOffset.UTC);
        asked(beaAccount);

        List<PendingRequest> pending = root.personalDataRequests.pending();

        assertEquals(List.of(Optional.of("ana"), Optional.of("bea")),
                pending.stream().map(PendingRequest::username).toList());
        assertEquals("12345678Z", pending.get(0).person().getNif());
    }

    @Test
    void anErasureTurnsDownTheNifTheErasedPersonAskedForAndKeepsNothingOfIt() throws BusinessException {
        long change = askedForNif(anaAccount, "87654321X");
        long erasure = asked(anaAccount);

        root.personalDataRequests.carryOutErasure(erasure);

        PersonalDataRequest turnedDown = work.forPersonalDataRequests().findById(change).orElseThrow();
        assertEquals(PersonalDataRequestStatus.REJECTED, turnedDown.getStatus());
        assertEquals("", turnedDown.getDetail(), "the new NIF is not kept");
        assertTrue(root.personalDataRequests.pending().isEmpty());
        assertThrows(BusinessException.class, () -> root.personalDataRequests.applyNifChange(change));
        assertTrue(work.forPeople().findById(ana.getPersonId()).orElseThrow().isErased(), "still erased");
    }

    @Test
    void neverGivesANifToSomeoneErasedMeanwhile() throws BusinessException {
        long change = askedForNif(anaAccount, "87654321X");
        Person anaPerson = work.forPeople().findById(ana.getPersonId()).orElseThrow();
        work.forPeople().anonymise(anaPerson);

        BusinessException refused = assertThrows(BusinessException.class,
                () -> root.personalDataRequests.applyNifChange(change));

        assertEquals("personaldata.erase.erased", refused.validation().orElseThrow().errors().get(0).code());
        assertTrue(work.forPeople().findById(ana.getPersonId()).orElseThrow().isErased());
    }

    @Test
    void listsEveryRequestTheLatestFirstEvenOfSomeoneErased() throws BusinessException {
        long erasure = asked(anaAccount);
        root.personalDataRequests.carryOutErasure(erasure);
        root.clock.set(NOW.plusHours(1), ZoneOffset.UTC);
        signIn(beaAccount);
        root.personalData.myData(bea.getPersonId());
        signIn(admin);

        List<LoggedRequest> history = root.personalDataRequests.history();

        assertEquals(List.of(PersonalDataRight.ACCESS, PersonalDataRight.ERASE),
                history.stream().map(logged -> logged.request().getKind()).toList());
        assertEquals(Optional.of("bea"), history.get(0).username());
        assertTrue(history.get(1).person().isErased(), "the request stays, the person no longer reads");
        assertEquals(Optional.empty(), history.get(1).username());
        assertEquals(PersonalDataRequestStatus.DONE, history.get(1).request().getStatus());
    }

    @Test
    void keepsTheHistoryForTheAdministrator() throws BusinessException {
        asked(anaAccount);
        signIn(anaAccount);

        assertEquals(AccessDeniedException.Reason.NOT_GRANTED, assertThrows(AccessDeniedException.class,
                () -> root.personalDataRequests.history()).reason());
    }

    @Test
    void keepsTheRequestsForTheAdministrator() throws BusinessException {
        long request = asked(anaAccount);
        signIn(anaAccount);

        assertEquals(AccessDeniedException.Reason.NOT_GRANTED, assertThrows(AccessDeniedException.class,
                () -> root.personalDataRequests.pending()).reason());
        assertEquals(AccessDeniedException.Reason.NOT_GRANTED, assertThrows(AccessDeniedException.class,
                () -> root.personalDataRequests.carryOutErasure(request)).reason());
        assertFalse(work.forPeople().findById(ana.getPersonId()).orElseThrow().isErased());
    }

    @Test
    void givesThePersonTheNifTheyAskedFor() throws BusinessException {
        long request = askedForNif(anaAccount, "87654321X");

        root.personalDataRequests.applyNifChange(request);

        assertEquals("87654321X", work.forPeople().findById(ana.getPersonId()).orElseThrow().getNif());
        PersonalDataRequest done = work.forPersonalDataRequests().findById(request).orElseThrow();
        assertEquals(PersonalDataRequestStatus.DONE, done.getStatus());
        assertEquals("", done.getDetail(), "the log keeps no NIF once it is resolved");
    }

    @Test
    void turnsDownAChangeOfNifLeavingTheOldOne() throws BusinessException {
        long request = askedForNif(anaAccount, "87654321X");

        root.personalDataRequests.rejectNifChange(request);

        assertEquals("12345678Z", work.forPeople().findById(ana.getPersonId()).orElseThrow().getNif());
        assertEquals(PersonalDataRequestStatus.REJECTED,
                work.forPersonalDataRequests().findById(request).orElseThrow().getStatus());
        assertTrue(root.personalDataRequests.pending().isEmpty());
    }

    @Test
    void refusesANifSomeoneTookMeanwhileAndChangesNothing() throws BusinessException {
        long request = askedForNif(anaAccount, "22222222J");
        member("22222222J", "Carl");

        assertEquals(List.of("personaldata.nif.taken"), root.personalDataRequests.pending().get(0).cannotCarryOut());
        BusinessException refused = assertThrows(BusinessException.class,
                () -> root.personalDataRequests.applyNifChange(request));

        assertEquals(List.of("personaldata.nif.taken"), codesOf(refused));
        assertEquals("12345678Z", work.forPeople().findById(ana.getPersonId()).orElseThrow().getNif());
        assertTrue(work.forPersonalDataRequests().findById(request).orElseThrow().isPending());
    }

    @Test
    void resolvesAChangeOfNifOnlyOnce() throws BusinessException {
        long request = askedForNif(anaAccount, "87654321X");
        root.personalDataRequests.rejectNifChange(request);

        assertEquals(List.of("personaldata.request.resolved"), codesOf(assertThrows(BusinessException.class,
                () -> root.personalDataRequests.applyNifChange(request))));
    }

    /** The person of the account asks for a new NIF; then the administrator signs in. */
    private long askedForNif(User account, String nif) throws BusinessException {
        signIn(account);
        Person person = work.forPeople().findById(account.getPersonId()).orElseThrow();
        root.personalData.correct(account.getPersonId(), new Correction(person.getVersion(), nif, person.getName(),
                person.getSurname(), person.getEmail(), person.getAddressLine1(), person.getAddressLine2()));
        signIn(admin);
        return work.forPersonalDataRequests().findPending().get(0).getId();
    }

    /** The person of the account asks for their erasure; then the administrator signs in. */
    private long asked(User account) throws BusinessException {
        signIn(account);
        long id = root.personalData.requestErasure(account.getPersonId(), account.getUsername()).getId();
        signIn(admin);
        return id;
    }

    /** Books a group as another member, then the administrator signs in. */
    private Booking bookAs(User booker, List<Long> attendees) throws BusinessException {
        signIn(booker);
        long bookerId = work.forMembers().findByPersonId(booker.getPersonId()).orElseThrow().getId();
        Booking booking = root.bookings.book(bookerId, pool, BookingKind.GROUP, hours(TEN), attendees);
        signIn(admin);
        return booking;
    }

    private void signIn(User user) throws BusinessException {
        root.session.login(root.users.principalOf(user));
    }

    private Employee employeeOf(Member member) {
        Employee employee = employee(member.getNif(), member.getName());
        employee.setWorkTeamId(work.forFacilities().findById(pool).orElseThrow().getWorkTeamId());
        return employee;
    }

    private static Employee employee(String nif, String name) {
        Employee employee = new Employee();
        employee.setNif(nif);
        employee.setName(name);
        employee.setSurname("Lopez");
        employee.setEmail(name.toLowerCase() + "@example.com");
        employee.setAddressLine1("Street 1");
        employee.setActive(true);
        return employee;
    }

    private Member member(String nif, String name) {
        return work.forMembers().save(new Member(0, 0, 0, 0, nif, name, "Lopez", name.toLowerCase() + "@example.com",
                "Street 1", "", true, MemberCategory.STANDARD, false));
    }

    private static String profileIn(byte[] zip) throws IOException {
        try (ZipInputStream entries = new ZipInputStream(new ByteArrayInputStream(zip), StandardCharsets.UTF_8)) {
            for (ZipEntry entry = entries.getNextEntry(); entry != null; entry = entries.getNextEntry())
                if (entry.getName().equals("profile.csv"))
                    return new String(entries.readAllBytes(), StandardCharsets.UTF_8);
        }
        return "";
    }

    private static List<String> codesOf(BusinessException refused) {
        return refused.validation().orElseThrow().errors().stream().map(ValidationError::code).toList();
    }
}
