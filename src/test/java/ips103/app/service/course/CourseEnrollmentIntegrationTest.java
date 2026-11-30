package ips103.app.service.course;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Course;
import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.Member;
import ips103.app.domain.entity.Receipt;
import ips103.app.domain.entity.User;
import ips103.app.domain.entity.User.Role;
import ips103.app.domain.value.CourseParticipation;
import ips103.app.persistence.UnitOfWork;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.memory.InMemoryCommandExecutor;
import ips103.app.persistence.memory.InMemoryUnitOfWork;
import ips103.app.persistence.sql.impl.SqlCommandExecutor;
import ips103.app.persistence.sql.impl.SqlUnitOfWork;
import ips103.app.persistence.sql.impl.utils.Database;
import ips103.app.service.Command;
import ips103.app.service.CommandExecutor;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.session.Principal;
import ips103.app.service.exceptions.AccessDeniedException;
import ips103.app.service.exceptions.AccessDeniedException.Reason;
import ips103.app.service.exceptions.BusinessException;

/** Authorization and receipt generation through the same composition used by the app. */
class CourseEnrollmentIntegrationTest {
    @TempDir Path temporary;
    private Connection connection;
    private UnitOfWork work;
    private InMemoryUnitOfWork memory;
    private CompositionRoot root;
    private int executed;
    private long courseId;

    @AfterEach void close() throws SQLException { if (connection != null) connection.close(); }

    private void setup(boolean sql) throws Exception {
        CommandExecutor delegate;
        if (sql) {
            String url = "jdbc:sqlite:" + temporary.resolve("integration.db");
            Database database = new Database() {
                @Override public Connection getConnection() {
                    try {
                        Connection opened = DriverManager.getConnection(url);
                        try (var statement = opened.createStatement()) { statement.execute("PRAGMA foreign_keys=ON"); }
                        return opened;
                    } catch (SQLException error) { throw new PersistenceException("Cannot open test database", error); }
                }
            };
            database.createDatabase();
            database.loadData();
            connection = database.getConnection();
            work = new SqlUnitOfWork(connection);
            delegate = new SqlCommandExecutor(database);
        } else {
            memory = new InMemoryUnitOfWork();
            work = memory;
            delegate = new InMemoryCommandExecutor(memory);
            Facility facility = new Facility();
            facility.setName("Gym");
            memory.forFacilities().add(facility);
            Employee coach = new Employee();
            coach.setNif("coach");
            coach.setName("Coach");
            coach.setSurname("Test");
            coach.setEmail("coach@example.com");
            coach.setAddressLine1("Test address");
            memory.forEmployees().save(coach);
        }
        root = new CompositionRoot(new CommandExecutor() {
            @Override public <T> T execute(Command<T> command) throws BusinessException {
                executed++;
                return delegate.execute(command);
            }
        });
        for (int i = 1; i <= 4; i++) {
            Member member = new Member();
            member.setNif("member-" + i);
            member.setName("Member " + i);
            member.setSurname("Test");
            member.setEmail("member" + i + "@example.com");
            member.setAddressLine1("Test address");
            work.forMembers().save(member);
        }
        on("2026-01-01");
        courseId = course("Yoga", "2026-01-01", "2026-03-31", 2800);
    }

    @ParameterizedTest @EnumSource(Role.class)
    void everyRoleCanManageItsOwnLinkedMembership(Role role) throws Exception {
        setup(false);
        login(1, role);
        assertEquals(CourseParticipation.NONE, root.courseEnrollments.listAvailable(1).get(0).participation());
        assertEquals(CourseParticipation.ENROLLED, root.courseEnrollments.signUp(1, courseId).participation());
        assertEquals(CourseParticipation.NONE, root.courseEnrollments.quit(1, courseId).participation());
        // Fill the course with other members, then join the queue as the original role.
        signUp(2, courseId, "2026-01-01");
        signUp(3, courseId, "2026-01-01");
        login(1, role);
        assertEquals(CourseParticipation.WAITING, root.courseEnrollments.joinWaitingList(1, courseId).participation());
    }

    @ParameterizedTest @EnumSource(Role.class)
    void everyRoleIsDeniedAnotherMembersCatalogAndMutations(Role role) throws Exception {
        setup(false);
        login(1, role);
        denyAll(2, Reason.ANOTHER_SUBJECT);
        assertTrue(work.forEnrollments().findHistory(2, courseId).isEmpty());
        assertTrue(work.forEnrollments().listWaiting(courseId).isEmpty());
    }

    @ParameterizedTest @EnumSource(value = Role.class, names = {"OPERATOR", "ADMIN"})
    void staffPermissionsRequireALinkedMembership(Role role) throws Exception {
        setup(false);
        root.session.login(Principal.fromEmployee(new User(1, 1, 0, "staff", role), 1));
        assertTrue(root.session.memberId().isEmpty());
        denyAll(1, Reason.ANOTHER_SUBJECT);
    }

    @Test void signedOutCallsAndCapturedIdsAfterSessionChangesAreDeniedBeforePersistence() throws Exception {
        setup(false);
        denyAll(1, Reason.NO_SESSION);
        login(1, Role.MEMBER);
        long capturedMemberId = root.session.memberId().orElseThrow();
        login(2, Role.MEMBER);
        denyAll(capturedMemberId, Reason.ANOTHER_SUBJECT);
        root.session.logout();
        denyAll(capturedMemberId, Reason.NO_SESSION);
    }

    @Test void coursePermissionsDoNotGrantMembersReceiptAdministration() throws Exception {
        setup(false);
        login(1, Role.MEMBER);
        var month = YearMonth.of(2026, 1);
        assertEquals(Reason.NOT_GRANTED, assertThrows(AccessDeniedException.class,
                () -> root.receipts.generate(month, month)).reason());
        assertEquals(Reason.NOT_GRANTED, assertThrows(AccessDeniedException.class,
                () -> root.receipts.list(month, month)).reason());
        assertEquals(0, executed);
    }

    @Test void memberAccountWithoutALinkedMembershipCannotUseMemberCoursePermissions() throws Exception {
        setup(false);
        root.session.login(new Principal(new User(1, 1, 1, "unlinked", Role.MEMBER), Set.of()));
        denyAll(1, Reason.ANOTHER_SUBJECT);
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void waitingMembersAreNotBilledUntilTheirPromotionDate(boolean sql) throws Exception {
        setup(sql);
        signUp(1, courseId, "2026-01-01");
        signUp(4, courseId, "2026-01-01");
        login(2, Role.MEMBER);
        root.courseEnrollments.joinWaitingList(2, courseId);
        login(3, Role.MEMBER);
        root.courseEnrollments.joinWaitingList(3, courseId);
        quit(1, courseId, "2026-02-01");
        assertEquals(LocalDate.of(2026, 2, 1),
                work.forEnrollments().findActive(2, courseId).orElseThrow().getEnrolledOn());
        assertTrue(work.forEnrollments().findHistory(3, courseId).isEmpty());
        var receipts = generate("2026-01", "2026-03", "2026-03-31");
        assertMonth(receipts, "2026-01", Set.of(1L, 4L));
        assertMonth(receipts, "2026-02", Set.of(1L, 2L, 4L)); // quitting day is billable
        assertMonth(receipts, "2026-03", Set.of(2L, 4L));
        assertEquals(7, receipts.size());
        assertTrue(generate("2026-01", "2026-03", "2026-04-01").isEmpty());
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void sameDayCancellationAndRepeatedEnrollmentChargeOneFullMonthlyFee(boolean sql) throws Exception {
        setup(sql);
        signUp(1, courseId, "2026-01-31");
        quit(1, courseId, "2026-01-31");
        signUp(1, courseId, "2026-02-01");
        quit(1, courseId, "2026-02-28");
        signUp(1, courseId, "2026-02-28");
        quit(1, courseId, "2026-02-28");
        assertEquals(3, work.forEnrollments().findHistory(1, courseId).size());
        var receipts = generate("2026-01", "2026-03", "2026-03-31");
        assertMonth(receipts, "2026-01", Set.of(1L));
        assertMonth(receipts, "2026-02", Set.of(1L));
        assertMonth(receipts, "2026-03", Set.of());
        assertEquals(2, receipts.size());
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void courseDatesAndEpisodesMustShareABillableDate(boolean sql) throws Exception {
        setup(sql);
        long bounded = course("Bounded", "2026-02-10", "2026-03-10", 2800);
        signUp(1, bounded, "2026-01-01");
        quit(1, bounded, "2026-01-31"); // before course start: no bill
        signUp(2, bounded, "2026-02-01");
        quit(2, bounded, "2026-02-10"); // inclusive first course day: full fee
        signUp(3, bounded, "2026-03-10");
        quit(3, bounded, "2026-03-10"); // inclusive final course day: full fee
        var receipts = generate("2026-01", "2026-04", "2026-04-30");
        assertMonth(receipts, "2026-01", Set.of());
        assertMonth(receipts, "2026-02", Set.of(2L));
        assertMonth(receipts, "2026-03", Set.of(3L));
        assertMonth(receipts, "2026-04", Set.of());
        assertEquals(2, receipts.size());
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void activeEpisodesStopBeingBilledWhenTheCourseEnds(boolean sql) throws Exception {
        setup(sql);
        long bounded = course("January", "2026-01-10", "2026-01-31", 2800);
        signUp(1, bounded, "2026-01-01");
        var receipts = generate("2025-12", "2026-03", "2026-03-31");
        assertMonth(receipts, "2026-01", Set.of(1L));
        assertEquals(1, receipts.size());
        quit(1, bounded, "2026-03-31");
        assertTrue(generate("2025-12", "2026-03", "2026-04-01").isEmpty());
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void issuedReceiptsSurviveCancellationRejoiningAndNewCourseFees(boolean sql) throws Exception {
        setup(sql);
        long future = course("February", "2026-02-01", "2026-02-28", 2800);
        signUp(1, future, "2026-01-01");
        List<Receipt> original = generate("2026-02", "2026-02", "2026-01-10");
        assertEquals(1, original.size());
        quit(1, future, "2026-01-20"); // current billing projection now has no overlap
        assertTrue(generate("2026-02", "2026-02", "2026-01-21").isEmpty());
        assertEquals(original, root.receipts.list(YearMonth.of(2026, 2), YearMonth.of(2026, 2)));
        signUp(1, future, "2026-02-02");
        quit(1, future, "2026-02-03");
        signUp(1, future, "2026-02-04");
        long extra = course("Pilates", "2026-02-01", "2026-02-28", 1700);
        signUp(1, extra, "2026-02-04");
        signUp(2, future, "2026-02-04");
        List<Receipt> newReceipts = generate("2026-02", "2026-02", "2026-02-28");
        assertEquals(1, newReceipts.size());
        assertEquals(2L, newReceipts.get(0).getMemberId());
        var listed = root.receipts.list(YearMonth.of(2026, 2), YearMonth.of(2026, 2));
        assertEquals(2, listed.size());
        assertEquals(original.get(0), listed.stream().filter(r -> r.getMemberId() == 1).findFirst().orElseThrow(),
                "every stored receipt field remains unchanged, including amount, courses, ID and version");
        assertMonth(listed, "2026-02", Set.of(1L, 2L));
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void inactiveMembershipCanInspectAndQuitWithoutErasingBillableHistory(boolean sql) throws Exception {
        setup(sql);
        signUp(1, courseId, "2026-01-01");
        if (sql) {
            try (var statement = connection.createStatement()) { statement.execute("UPDATE Members SET active=0 WHERE id=1"); }
        } else memory.forMembers().deactivate(1);
        assertFalse(root.courseEnrollments.listAvailable(1).get(0).memberActive());
        quit(1, courseId, "2026-02-01");
        var receipts = generate("2026-01", "2026-03", "2026-03-31");
        assertMonth(receipts, "2026-01", Set.of(1L));
        assertMonth(receipts, "2026-02", Set.of(1L));
        assertMonth(receipts, "2026-03", Set.of());
        assertEquals(2, receipts.size());
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void distinctCoursesKeepBothFeesInOneReceiptWithoutDuplicatingEpisodes(boolean sql) throws Exception {
        setup(sql);
        long other = course("Pilates", "2026-01-01", "2026-03-31", 1700);
        signUp(1, courseId, "2026-01-01");
        quit(1, courseId, "2026-01-02");
        signUp(1, courseId, "2026-01-03");
        signUp(1, other, "2026-01-03");
        var receipts = generate("2026-01", "2026-01", "2026-01-31");
        assertEquals(1, receipts.size());
        assertEquals(1L, receipts.get(0).getMemberId());
        assertEquals(4500, receipts.get(0).getAmountCents(),
                "deduplicate episodes by course ID, while keeping the fees of distinct courses");
    }

    private void denyAll(long memberId, Reason reason) {
        int before = executed;
        assertEquals(reason, assertThrows(AccessDeniedException.class,
                () -> root.courseEnrollments.listAvailable(memberId)).reason());
        assertEquals(reason, assertThrows(AccessDeniedException.class,
                () -> root.courseEnrollments.signUp(memberId, courseId)).reason());
        assertEquals(reason, assertThrows(AccessDeniedException.class,
                () -> root.courseEnrollments.joinWaitingList(memberId, courseId)).reason());
        assertEquals(reason, assertThrows(AccessDeniedException.class,
                () -> root.courseEnrollments.quit(memberId, courseId)).reason());
        assertEquals(before, executed, "denial must happen before opening a persistence transaction");
    }

    private void login(long memberId, Role role) {
        var member = work.forMembers().findById(memberId).orElseThrow();
        var user = new User(memberId, 1, member.getPersonId(), "member" + memberId, role);
        root.session.login(new Principal(user, role == Role.MEMBER ? Set.of(Owner.fromMemberId(memberId))
                : Set.of(Owner.fromEmployeeId(1), Owner.fromMemberId(memberId))));
    }

    private void on(String date) {
        root.clock.set(LocalDate.parse(date).atTime(12, 0), ZoneId.of("Europe/Madrid"));
    }

    private long course(String name, String start, String end, long fee) {
        Course course = new Course(0, 0, name, fee, 1, 1, LocalDate.parse(start), LocalDate.parse(end),
                EnumSet.of(DayOfWeek.MONDAY), LocalTime.of(9, 0), 1, 2, 1);
        work.forCourses().create(course);
        return course.getId();
    }

    private void signUp(long memberId, long course, String date) throws BusinessException {
        on(date);
        login(memberId, Role.MEMBER);
        root.courseEnrollments.signUp(memberId, course);
    }

    private void quit(long memberId, long course, String date) throws BusinessException {
        on(date);
        login(memberId, Role.MEMBER);
        root.courseEnrollments.quit(memberId, course);
    }

    private List<Receipt> generate(String first, String last, String issueDate) throws BusinessException {
        on(issueDate);
        root.session.login(Principal.fromEmployee(new User(100, 1, 1, "admin", Role.ADMIN), 1));
        return root.receipts.generate(YearMonth.parse(first), YearMonth.parse(last));
    }

    private static void assertMonth(List<Receipt> receipts, String month, Set<Long> expectedMembers) {
        var period = YearMonth.parse(month);
        var matches = receipts.stream().filter(r -> r.getPeriodStart().equals(period.atDay(1))).toList();
        assertEquals(expectedMembers, matches.stream().map(Receipt::getMemberId).collect(Collectors.toSet()), month);
        assertEquals(expectedMembers.size(), matches.size(), "one receipt per member/month");
        matches.forEach(receipt -> {
            assertEquals(2800, receipt.getAmountCents(), "full monthly fee without proration or duplicates");
            assertEquals(period.atEndOfMonth(), receipt.getPeriodEnd());
        });
    }
}
