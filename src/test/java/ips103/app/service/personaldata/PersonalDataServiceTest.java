package ips103.app.service.personaldata;

import static ips103.app.domain.validation.booking.TestSlots.hours;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Booking;
import ips103.app.domain.entity.Course;
import ips103.app.domain.entity.CourseWaitingEntry;
import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.Member;
import ips103.app.domain.entity.Pass;
import ips103.app.domain.entity.PassPurchase;
import ips103.app.domain.entity.Person;
import ips103.app.domain.entity.PersonalDataRequest;
import ips103.app.domain.entity.Ticket;
import ips103.app.domain.entity.TicketComment;
import ips103.app.domain.entity.TicketHistoryEntry;
import ips103.app.domain.entity.User;
import ips103.app.domain.entity.User.Role;
import ips103.app.domain.value.BookingKind;
import ips103.app.domain.value.BookingStatus;
import ips103.app.domain.value.MemberCategory;
import ips103.app.domain.value.PassPaymentMethod;
import ips103.app.domain.value.PersonalDataRight;
import ips103.app.domain.validation.ValidationError;
import ips103.app.domain.value.PoolReadings;
import ips103.app.domain.value.TicketCommentType;
import ips103.app.domain.value.TicketStatus;
import ips103.app.domain.value.TicketType;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.memory.InMemoryCommandExecutor;
import ips103.app.persistence.memory.InMemoryUnitOfWork;
import ips103.app.service.exceptions.AccessDeniedException;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.personaldata.PersonalDataService.Account;
import ips103.app.service.personaldata.PersonalDataService.CoachedCourse;
import ips103.app.service.personaldata.PersonalDataService.Correction;
import ips103.app.service.personaldata.PersonalDataService.Employment;
import ips103.app.service.personaldata.PersonalDataService.HeldBooking;
import ips103.app.service.personaldata.PersonalDataService.HeldChange;
import ips103.app.service.personaldata.PersonalDataService.HeldComment;
import ips103.app.service.personaldata.PersonalDataService.HeldMeasurement;
import ips103.app.service.personaldata.PersonalDataService.HeldTicket;
import ips103.app.service.personaldata.PersonalDataService.Involvement;
import ips103.app.service.personaldata.PersonalDataService.Membership;
import ips103.app.service.personaldata.PersonalDataService.PersonalData;
import ips103.app.service.personaldata.PersonalDataService.WaitingCourse;

/**
 * Tests of the rights a person has over the data the club holds about them.
 */
class PersonalDataServiceTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 2, 9, 0);
    private static final LocalDateTime TEN = LocalDateTime.of(2026, 11, 3, 10, 0);

    private InMemoryUnitOfWork work;
    private CompositionRoot root;
    private long pool;
    private Member ana;
    private Member bea;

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
        signIn(ana, "ana");
    }

    @Test
    void givesAMemberEverythingTheClubHoldsAboutThem() throws BusinessException {
        root.bookings.book(ana.getId(), pool, BookingKind.GROUP, hours(TEN), List.of(ana.getId(), bea.getId()));

        PersonalData data = root.personalData.myData(ana.getPersonId());

        assertEquals("12345678Z", data.person().getNif());
        assertEquals(Optional.of(new Account("ana", Role.MEMBER)), data.account());
        assertTrue(data.membership().orElseThrow().active());
        assertTrue(data.employment().isEmpty(), "Ana does not work at the club");
        assertEquals(1, data.passes().size());
        assertEquals(List.of(new HeldBooking("Pool", BookingKind.GROUP, TEN, TEN.plusHours(1),
                data.bookings().get(0).status(), true, 2)), data.bookings(),
                "the other attendee appears only by count");
        assertTrue(data.timeOff().isEmpty() && data.tickets().isEmpty());
    }

    @Test
    void recordsEachAccessWithoutTheData() throws BusinessException {
        root.personalData.myData(ana.getPersonId());
        root.clock.set(NOW.plusHours(1), ZoneOffset.UTC);

        List<PersonalDataRequest> requests = root.personalData.myData(ana.getPersonId()).requests();

        assertEquals(List.of(NOW.plusHours(1), NOW), requests.stream().map(PersonalDataRequest::getRequestedAt).toList(),
                "the latest first, this one included");
        assertTrue(requests.stream().allMatch(request -> request.getKind() == PersonalDataRight.ACCESS
                && request.getActedBy() == ana.getPersonId()));
    }

    @Test
    void deniesTheDataOfAnotherPersonAndRecordsNothing() {
        AccessDeniedException denied = assertThrows(AccessDeniedException.class,
                () -> root.personalData.myData(bea.getPersonId()));

        assertEquals(AccessDeniedException.Reason.ANOTHER_SUBJECT, denied.reason());
        assertTrue(work.forPersonalDataRequests().findOfPerson(bea.getPersonId()).isEmpty());
    }

    @Test
    void deniesTheDataWithoutASession() {
        root.session.logout();

        assertEquals(AccessDeniedException.Reason.NO_SESSION, assertThrows(AccessDeniedException.class,
                () -> root.personalData.myData(ana.getPersonId())).reason());
    }

    @Test
    void aPersonWhoIsBothEmployeeAndMemberSeesBothRolesInOnePlace() throws BusinessException {
        work.forEmployees().save(employeeOf(ana));

        PersonalData data = root.personalData.myData(ana.getPersonId());

        assertTrue(data.membership().isPresent());
        assertEquals(Optional.of("Team Pool"), data.employment().orElseThrow().workTeam());
    }

    @Test
    void givesEverythingTheOtherFeaturesKeepAboutThePerson() throws Exception {
        Employee employee = work.forEmployees().save(employeeOf(ana));
        Employee boss = work.forEmployees().save(employeeOf(member("33333333P", "Boss")));
        Course yoga = course(boss.getId());
        Course swim = course(employee.getId());
        Ticket leak = work.forTickets().save(new Ticket(0, 0, pool, TicketType.INSTALLATIONS, "Leak",
                TicketStatus.ASSIGNED, boss.getId(), employee.getId(), NOW.toLocalDate(), NOW, NOW));
        work.forTickets().addComment(new TicketComment(0, leak.getId(), employee.getId(), TicketCommentType.COMMENT,
                "On it", NOW));
        work.forTickets().addHistoryEntry(new TicketHistoryEntry(0, leak.getId(), employee.getId(), "status",
                "OPEN", "ASSIGNED", NOW));
        work.forPoolMeasurements().save(pool, employee.getId(), NOW, new PoolReadings(BigDecimal.valueOf(7.4),
                BigDecimal.ONE, BigDecimal.TEN, BigDecimal.TEN, BigDecimal.TEN));
        work.forPassPurchases().save(new PassPurchase(0, ana.getId(), NOW, 5000, 20, 0, 0, 4000,
                PassPaymentMethod.CARD, "token"));
        work.forEnrollments().addWaiting(new CourseWaitingEntry(0, ana.getId(), yoga.getId(), NOW.toLocalDate()));

        PersonalData data = root.personalData.myData(ana.getPersonId());

        Membership membership = data.membership().orElseThrow();
        assertEquals(ana.getId(), membership.number());
        assertEquals(MemberCategory.STANDARD, membership.category());
        assertEquals(List.of(4000), membership.purchases().stream().map(PassPurchase::getTotalCents).toList());
        assertEquals(List.of(new WaitingCourse("Yoga " + boss.getId(), NOW.toLocalDate())), membership.waiting());
        Employment employment = data.employment().orElseThrow();
        assertEquals(employee.getId(), employment.number());
        assertEquals(List.of("On it"), employment.comments().stream().map(HeldComment::text).toList());
        assertEquals(List.of(new HeldChange(leak.getId(), "status", Optional.of("OPEN"), Optional.of("ASSIGNED"), NOW)),
                employment.changes());
        assertEquals(List.of(new HeldMeasurement("Pool", NOW)), employment.measurements());
        assertEquals(List.of(swim.getName()), employment.coached().stream().map(CoachedCourse::course).toList());
        assertEquals(List.of(List.of(Involvement.ASSIGNEE)),
                data.tickets().stream().map(HeldTicket::involvement).toList(), "a ticket assigned to them");

        Map<String, String> files = unzip(root.personalData.export(ana.getPersonId()));
        for (String file : List.of("pass-purchases.csv", "waiting-lists.csv", "ticket-comments.csv",
                "ticket-changes.csv", "pool-measurements.csv", "courses-given.csv"))
            assertEquals(2, files.get(file).split("\r\n").length, file + ": the header and one row");
    }

    @Test
    void packsEveryBlockInAZipAndRecordsTheDownload() throws Exception {
        root.bookings.book(ana.getId(), pool, BookingKind.GROUP, hours(TEN), List.of(ana.getId(), bea.getId()));

        Map<String, String> files = unzip(root.personalData.export(ana.getPersonId()));

        assertEquals(List.of("profile.csv", "passes.csv", "pass-purchases.csv", "bookings.csv", "courses.csv",
                "waiting-lists.csv", "receipts.csv", "schedule.csv", "time-off.csv", "tickets.csv",
                "ticket-comments.csv", "ticket-changes.csv", "pool-measurements.csv", "courses-given.csv",
                "requests.csv"), List.copyOf(files.keySet()));
        assertTrue(files.get("profile.csv").contains("\"12345678Z\";\"Ana\";\"Lopez\""), files.get("profile.csv"));
        assertEquals(2, files.get("bookings.csv").split("\r\n").length, "the header and the booking");
        assertTrue(files.get("requests.csv").contains("\"EXPORT\""), "the download itself is in the log");
        assertEquals(List.of(PersonalDataRight.EXPORT), kindsOf(ana));
    }

    @Test
    void deniesDownloadingTheDataOfAnotherPerson() {
        assertEquals(AccessDeniedException.Reason.ANOTHER_SUBJECT, assertThrows(AccessDeniedException.class,
                () -> root.personalData.export(bea.getPersonId())).reason());
        assertTrue(kindsOf(bea).isEmpty());
    }

    @Test
    void asksForTheErasureAndChangesNothingUntilTheAdministratorCarriesItOut() throws BusinessException {
        PersonalDataRequest request = root.personalData.requestErasure(ana.getPersonId(), " ana ");

        assertTrue(request.isPending());
        assertEquals(PersonalDataRight.ERASE, request.getKind());
        assertEquals(ana.getPersonId(), request.getActedBy());
        assertEquals(Optional.of(NOW), root.personalData.myData(ana.getPersonId()).pendingErasure()
                .map(PersonalDataRequest::getRequestedAt));
        Booking booking = root.bookings.book(ana.getId(), pool, BookingKind.INDIVIDUAL, hours(TEN),
                List.of(ana.getId()));
        assertNothingErased(booking);
    }

    @Test
    void refusesASecondRequestOfErasure() throws BusinessException {
        root.personalData.requestErasure(ana.getPersonId(), "ana");

        BusinessException refused = assertThrows(BusinessException.class,
                () -> root.personalData.requestErasure(ana.getPersonId(), "ana"));

        assertEquals(List.of("personaldata.erase.alreadyRequested"), codesOf(refused));
        assertEquals(1, work.forPersonalDataRequests().findPending().size());
    }

    @Test
    void refusesAConfirmationThatIsNotTheUsernameAndRecordsNothing() {
        BusinessException refused = assertThrows(BusinessException.class,
                () -> root.personalData.requestErasure(ana.getPersonId(), "Ana"));

        assertEquals(List.of("personaldata.erase.confirmation"), codesOf(refused));
        assertTrue(work.forPersonalDataRequests().findOfPerson(ana.getPersonId()).isEmpty());
    }

    @Test
    void letsSomeoneWhoStillWorksAtTheClubAskForTheErasure() throws BusinessException {
        work.forEmployees().save(employeeOf(ana));

        assertTrue(root.personalData.requestErasure(ana.getPersonId(), "ana").isPending());
    }

    @Test
    void deniesAskingForTheErasureOfAnotherPerson() {
        assertEquals(AccessDeniedException.Reason.ANOTHER_SUBJECT, assertThrows(AccessDeniedException.class,
                () -> root.personalData.requestErasure(bea.getPersonId(), "bea")).reason());
        assertTrue(work.forPersonalDataRequests().findOfPerson(bea.getPersonId()).isEmpty());
    }

    @Test
    void objectsToBeingFoundSoNobodyElseCanAddThem() throws BusinessException {
        root.personalData.setFindable(ana.getPersonId(), false);

        assertEquals(List.of(PersonalDataRight.OBJECT), kindsOf(ana));
        assertTrue(root.bookings.listMembers().stream().anyMatch(member -> member.memberId() == ana.getId()),
                "Ana still finds herself to book");
        signIn(bea, "bea");
        assertTrue(root.bookings.listMembers().stream().noneMatch(member -> member.memberId() == ana.getId()),
                "Bea no longer finds her");
        BusinessException refused = assertThrows(BusinessException.class, () -> root.bookings.book(bea.getId(),
                pool, BookingKind.GROUP, hours(TEN), List.of(bea.getId(), ana.getId())));
        assertEquals(List.of("booking.attendee.notFindable"), codesOf(refused));
        assertTrue(work.forBookings().findOfMember(bea.getId()).isEmpty(), "nothing is booked");
    }

    @Test
    void stillBooksOnTheirOwnOnceTheyObject() throws BusinessException {
        root.personalData.setFindable(ana.getPersonId(), false);

        root.bookings.book(ana.getId(), pool, BookingKind.GROUP, hours(TEN), List.of(ana.getId(), bea.getId()));

        assertEquals(1, work.forBookings().findOfMember(ana.getId()).size());
    }

    @Test
    void recordsOnlyAChoiceThatChangesSomething() throws BusinessException {
        root.personalData.setFindable(ana.getPersonId(), true);

        assertTrue(kindsOf(ana).isEmpty());
        assertTrue(root.personalData.myData(ana.getPersonId()).findable());
    }

    @Test
    void deniesDecidingWhetherAnotherPersonCanBeFound() {
        assertEquals(AccessDeniedException.Reason.ANOTHER_SUBJECT, assertThrows(AccessDeniedException.class,
                () -> root.personalData.setFindable(bea.getPersonId(), false)).reason());
        assertTrue(work.forPeople().isFindable(bea.getPersonId()));
    }

    @Test
    void correctsTheDataOfThePersonAndRecordsIt() throws BusinessException {
        Person person = work.forPeople().findById(ana.getPersonId()).orElseThrow();

        Person saved = root.personalData.correct(ana.getPersonId(), new Correction(person.getVersion(), "12345678Z",
                " Ana Maria ", "Lopez Diaz", "ana.maria@example.com", "Street 9", "Floor 2"));

        Person stored = work.forPeople().findById(ana.getPersonId()).orElseThrow();
        assertEquals(List.of("Ana Maria", "Lopez Diaz", "ana.maria@example.com", "Street 9", "Floor 2"),
                List.of(stored.getName(), stored.getSurname(), stored.getEmail(), stored.getAddressLine1(),
                        stored.getAddressLine2()));
        assertEquals(stored.getVersion(), saved.getVersion());
        assertEquals("Ana Maria", work.forMembers().findById(ana.getId()).orElseThrow().getName(),
                "the membership reads the person");
        assertEquals(List.of(PersonalDataRight.RECTIFY), kindsOf(ana));
    }

    @Test
    void asksTheAdministratorForANewNifAndKeepsTheOldOneMeanwhile() throws BusinessException {
        root.personalData.correct(ana.getPersonId(), correctionOf(ana, " 87654321x "));

        assertEquals("12345678Z", work.forPeople().findById(ana.getPersonId()).orElseThrow().getNif());
        assertEquals(List.of(PersonalDataRight.CHANGE_NIF), kindsOf(ana), "nothing else changed");
        assertEquals("87654321X", root.personalData.myData(ana.getPersonId()).pendingNifChange().orElseThrow()
                .getDetail());
    }

    @Test
    void refusesEveryBrokenRuleAtOnceAndSavesNothing() {
        Person person = work.forPeople().findById(ana.getPersonId()).orElseThrow();

        BusinessException refused = assertThrows(BusinessException.class, () -> root.personalData.correct(
                ana.getPersonId(), new Correction(person.getVersion(), "1234", " ", "Lopez", "ana", "Street 1", "")));

        assertEquals(List.of("personaldata.name.required", "personaldata.email.invalid", "personaldata.nif.invalid"),
                codesOf(refused));
        assertEquals("Ana", work.forPeople().findById(ana.getPersonId()).orElseThrow().getName());
        assertTrue(kindsOf(ana).isEmpty());
    }

    @Test
    void refusesANifSomeoneElseHas() {
        BusinessException refused = assertThrows(BusinessException.class,
                () -> root.personalData.correct(ana.getPersonId(), correctionOf(ana, bea.getNif())));

        assertEquals(List.of("personaldata.nif.taken"), codesOf(refused));
        assertTrue(kindsOf(ana).isEmpty());
    }

    @Test
    void refusesASecondChangeOfNifWhileOneWaits() throws BusinessException {
        root.personalData.correct(ana.getPersonId(), correctionOf(ana, "22222222J"));

        BusinessException refused = assertThrows(BusinessException.class,
                () -> root.personalData.correct(ana.getPersonId(), correctionOf(ana, "33333333P")));

        assertEquals(List.of("personaldata.nif.alreadyRequested"), codesOf(refused));
        assertEquals(1, work.forPersonalDataRequests().findPending().size());
    }

    @Test
    void refusesAnEmailSomeoneOnTheStaffUses() {
        Employee boss = employeeOf(member("33333333P", "Boss"));
        boss.setEmail("boss@example.com");
        work.forEmployees().save(boss);
        Person person = work.forPeople().findById(ana.getPersonId()).orElseThrow();

        BusinessException refused = assertThrows(BusinessException.class, () -> root.personalData.correct(
                ana.getPersonId(), new Correction(person.getVersion(), person.getNif(), "Ana", "Lopez",
                        "boss@example.com", "Street 1", "")));

        assertEquals(List.of("personaldata.email.taken"), codesOf(refused));
    }

    @Test
    void doesNotOverwriteAChangeMadeMeanwhile() {
        Person person = work.forPeople().findById(ana.getPersonId()).orElseThrow();
        Correction stale = new Correction(person.getVersion() - 1, person.getNif(), "Anna", "Lopez",
                person.getEmail(), "Street 1", "");

        assertThrows(PersistenceException.class, () -> root.personalData.correct(ana.getPersonId(), stale));

        assertEquals("Ana", work.forPeople().findById(ana.getPersonId()).orElseThrow().getName());
        assertTrue(kindsOf(ana).isEmpty(), "nothing is recorded either");
    }

    @Test
    void deniesCorrectingTheDataOfAnotherPerson() {
        assertEquals(AccessDeniedException.Reason.ANOTHER_SUBJECT, assertThrows(AccessDeniedException.class,
                () -> root.personalData.correct(bea.getPersonId(), correctionOf(bea, bea.getNif()))).reason());
    }

    /** The data the person holds, with another NIF. */
    private Correction correctionOf(Member member, String nif) {
        Person person = work.forPeople().findById(member.getPersonId()).orElseThrow();
        return new Correction(person.getVersion(), nif, person.getName(), person.getSurname(), person.getEmail(),
                person.getAddressLine1(), person.getAddressLine2());
    }

    private List<PersonalDataRight> kindsOf(Member member) {
        return work.forPersonalDataRequests().findOfPerson(member.getPersonId()).stream()
                .map(PersonalDataRequest::getKind).toList();
    }

    private void assertNothingErased(Booking booking) {
        assertEquals("12345678Z", work.forPeople().findById(ana.getPersonId()).orElseThrow().getNif());
        assertTrue(work.forUsers().findByPersonId(ana.getPersonId()).isPresent());
        assertTrue(work.forMembers().findById(ana.getId()).orElseThrow().isActive());
        assertEquals(BookingStatus.ACTIVE, work.forBookings().findById(booking.getId()).orElseThrow().getStatus());
    }

    /** Each file of a ZIP and its text, in the order they were written. */
    private static Map<String, String> unzip(byte[] zip) throws IOException {
        Map<String, String> files = new LinkedHashMap<>();
        try (ZipInputStream entries = new ZipInputStream(new ByteArrayInputStream(zip), StandardCharsets.UTF_8)) {
            for (ZipEntry entry = entries.getNextEntry(); entry != null; entry = entries.getNextEntry())
                files.put(entry.getName(), new String(entries.readAllBytes(), StandardCharsets.UTF_8));
        }
        return files;
    }

    private static List<String> codesOf(BusinessException refused) {
        return refused.validation().orElseThrow().errors().stream().map(ValidationError::code).toList();
    }

    private Employee employeeOf(Member member) {
        Employee employee = new Employee();
        employee.setNif(member.getNif());
        employee.setName(member.getName());
        employee.setSurname(member.getSurname());
        employee.setEmail(member.getEmail());
        employee.setAddressLine1(member.getAddressLine1());
        employee.setActive(true);
        employee.setWorkTeamId(work.forFacilities().findById(pool).orElseThrow().getWorkTeamId());
        return employee;
    }

    private Course course(long coachId) {
        Course course = new Course();
        course.setName("Yoga " + coachId);
        course.setMonthlyFeeCents(1000);
        course.setStartDate(NOW.toLocalDate());
        course.setEndDate(NOW.toLocalDate().plusMonths(2));
        course.setFacilityId(pool);
        course.setCoachId(coachId);
        course.setDays(EnumSet.of(DayOfWeek.MONDAY));
        course.setSessionStart(LocalTime.of(18, 0));
        course.setSessionHours(1);
        course.setCapacity(10);
        course.setQuorum(2);
        work.forCourses().create(course);
        return course;
    }

    private void signIn(Member member, String username) throws BusinessException {
        User user = work.forUsers().save(new User(0, 0, member.getPersonId(), username, Role.MEMBER));
        root.session.login(root.users.principalOf(user));
    }

    private Member member(String nif, String name) {
        return work.forMembers().save(new Member(0, 0, 0, 0, nif, name, "Lopez", name.toLowerCase() + "@example.com",
                "Street 1", "", true, MemberCategory.STANDARD, false));
    }
}
