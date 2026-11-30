package ips103.app.service.course;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Course;
import ips103.app.domain.entity.CourseEnrollment;
import ips103.app.domain.entity.CourseWaitingEntry;
import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.Member;
import ips103.app.domain.validation.ValidationError;
import ips103.app.domain.value.CourseParticipation;
import ips103.app.domain.value.MemberCourseSummary;
import ips103.app.persistence.UnitOfWork;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.memory.InMemoryCommandExecutor;
import ips103.app.persistence.memory.InMemoryUnitOfWork;
import ips103.app.persistence.sql.impl.SqlCommandExecutor;
import ips103.app.persistence.sql.impl.SqlUnitOfWork;
import ips103.app.persistence.sql.impl.utils.Database;
import ips103.app.service.CommandExecutor;
import ips103.app.service.WriteCommand;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.course.impl.CourseEnrollmentServiceImpl;
import ips103.app.service.course.impl.command.JoinCourseWaitingList;
import ips103.app.service.course.impl.command.ListMemberCourses;
import ips103.app.service.course.impl.command.QuitCourse;
import ips103.app.service.course.impl.command.SignUpForCourse;
import ips103.app.service.exceptions.AccessDeniedException;
import ips103.app.service.exceptions.BusinessException;

/** Runs the use cases against both adapters; races use independent SQLite connections. */
class CourseEnrollmentServiceTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 28);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-27T23:30:00Z"), ZoneId.of("Europe/Madrid"));
    @TempDir Path temporary;
    private Connection connection;
    private Database database;
    private InMemoryUnitOfWork memory;
    private UnitOfWork work;
    private CommandExecutor executor;
    private CourseEnrollmentService service;
    private long courseId;
    private volatile CountDownLatch observeConnection;

    @AfterEach void close() throws Exception { if (connection != null) connection.close(); }

    private void setup(boolean sql) throws Exception {
        if (sql) {
            String url = "jdbc:sqlite:" + temporary.resolve("enrollment.db");
            database = new Database() {
                @Override public Connection getConnection() {
                    try {
                        Connection opened = DriverManager.getConnection(url);
                        try (var statement = opened.createStatement()) { statement.execute("PRAGMA foreign_keys=ON"); }
                        var observed = observeConnection;
                        if (observed != null) observed.countDown();
                        return opened;
                    } catch (SQLException e) { throw new PersistenceException("Cannot open test database", e); }
                }
            };
            database.createDatabase();
            database.loadData();
            connection = database.getConnection();
            work = new SqlUnitOfWork(connection);
            executor = new SqlCommandExecutor(database);
        } else {
            memory = new InMemoryUnitOfWork();
            work = memory;
            executor = new InMemoryCommandExecutor(memory);
            Facility facility = new Facility();
            facility.setName("Gym");
            memory.forFacilities().add(facility);
            Employee coach = new Employee();
            coach.setNif("coach");
            coach.setName("System");
            coach.setSurname("Administrator");
            coach.setEmail("coach@example.com");
            coach.setAddressLine1("Test");
            memory.forEmployees().save(coach);
        }
        for (int i = 1; i <= 5; i++) {
            Member member = new Member();
            member.setNif("member-" + i);
            member.setName("Member " + i);
            member.setSurname("Test");
            member.setEmail("member" + i + "@example.com");
            member.setAddressLine1("Test address");
            work.forMembers().save(member);
        }
        service = new CourseEnrollmentServiceImpl(executor, CLOCK);
        courseId = course("Yoga", TODAY.minusDays(10), TODAY.plusDays(30));
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void signupRetryQuitAndRejoinPreserveEpisodesAndCapacity(boolean sql) throws Exception {
        setup(sql);
        var enrolled = service.signUp(1, courseId);
        assertEquals(CourseParticipation.ENROLLED, enrolled.participation());
        assertEquals(0, enrolled.freePlaces());
        assertEquals(enrolled, service.signUp(1, courseId));
        assertEquals(TODAY, work.forEnrollments().findActive(1, courseId).orElseThrow().getEnrolledOn());
        assertEquals(1, work.forEnrollments().findHistory(1, courseId).size());
        reject("courseEnrollment.course.full", () -> service.signUp(2, courseId));
        reject("courseEnrollment.alreadyEnrolled", () -> service.joinWaitingList(1, courseId));
        assertEquals(1, service.quit(1, courseId).freePlaces());
        assertEquals(TODAY, work.forEnrollments().findHistory(1, courseId).get(0).getCancelledOn());
        assertEquals(1, service.quit(1, courseId).freePlaces());
        assertEquals(CourseParticipation.ENROLLED, service.signUp(1, courseId).participation());
        assertEquals(2, work.forEnrollments().findHistory(1, courseId).size());
        assertEquals(2, work.forCourses().findById(courseId).orElseThrow().getCapacity());
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void queueRetriesRetainOrderAndQuitPromotesOnlyItsFirstMember(boolean sql) throws Exception {
        setup(sql);
        service.signUp(1, courseId);
        assertEquals(OptionalInt.of(1), service.joinWaitingList(2, courseId).waitingPosition());
        assertEquals(OptionalInt.of(2), service.joinWaitingList(3, courseId).waitingPosition());
        long entry = work.forEnrollments().findWaiting(2, courseId).orElseThrow().getId();
        assertEquals(OptionalInt.of(1), service.joinWaitingList(2, courseId).waitingPosition());
        assertEquals(entry, work.forEnrollments().findWaiting(2, courseId).orElseThrow().getId());
        reject("courseEnrollment.waiting", () -> service.signUp(2, courseId));
        reject("courseEnrollment.waiting", () -> service.quit(2, courseId));
        assertEquals(0, service.quit(1, courseId).freePlaces());
        assertEquals(CourseParticipation.ENROLLED, service.listAvailable(2).get(0).participation());
        assertEquals(TODAY, work.forEnrollments().findActive(2, courseId).orElseThrow().getEnrolledOn());
        assertEquals(OptionalInt.of(1), service.listAvailable(3).get(0).waitingPosition());
        service.quit(1, courseId); // retry must not promote a second member
        assertTrue(work.forEnrollments().findActive(3, courseId).isEmpty());
        assertTrue(work.forEnrollments().findWaiting(2, courseId).isEmpty());
        reject("courseEnrollment.waiting", () -> service.signUp(5, courseId));
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void inactiveMembersCanInspectQuitAndRetryButCannotJoinOrBePromoted(boolean sql) throws Exception {
        setup(sql);
        service.signUp(1, courseId);
        service.joinWaitingList(2, courseId);
        service.joinWaitingList(3, courseId);
        deactivate(1);
        deactivate(2);
        assertFalse(service.listAvailable(1).get(0).memberActive());
        assertEquals(CourseParticipation.ENROLLED, service.signUp(1, courseId).participation());
        assertEquals(OptionalInt.of(1), service.joinWaitingList(2, courseId).waitingPosition());
        service.quit(1, courseId);
        assertTrue(work.forEnrollments().findWaiting(2, courseId).isEmpty());
        assertTrue(work.forEnrollments().findActive(3, courseId).isPresent());
        reject("courseEnrollment.member.inactive", () -> service.signUp(1, courseId));
        reject("courseEnrollment.member.inactive", () -> service.joinWaitingList(2, courseId));
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void noEligibleWaitingMemberLeavesAFreePlace(boolean sql) throws Exception {
        setup(sql);
        service.signUp(1, courseId);
        service.joinWaitingList(2, courseId);
        deactivate(2);
        assertEquals(1, service.quit(1, courseId).freePlaces());
        assertTrue(work.forEnrollments().listWaiting(courseId).isEmpty());
        assertEquals(CourseParticipation.ENROLLED, service.signUp(3, courseId).participation());
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void staleRequestsNeverChangeActionOrBypassAnExistingQueue(boolean sql) throws Exception {
        setup(sql);
        reject("courseEnrollment.course.hasPlaces", () -> service.joinWaitingList(1, courseId));
        assertTrue(work.forEnrollments().findHistory(1, courseId).isEmpty());
        work.forEnrollments().addWaiting(new CourseWaitingEntry(0, 2, courseId, TODAY));
        reject("courseEnrollment.waiting", () -> service.signUp(1, courseId));
        assertEquals(1, work.forEnrollments().listWaiting(courseId).size());
        assertEquals(1, work.forEnrollments().countActive(courseId));
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void catalogUsesClockZoneAndIncludesEndDateWithOrderedDetails(boolean sql) throws Exception {
        setup(sql);
        long ended = course("Ended", TODAY.minusDays(20), TODAY.minusDays(1));
        long beta = course("Beta", TODAY, TODAY);
        long alpha = course("Alpha", TODAY, TODAY.plusDays(1));
        long future = course("Future", TODAY.plusDays(1), TODAY.plusDays(10));
        var catalog = service.listAvailable(1);
        assertEquals(List.of(courseId, alpha, beta, future), catalog.stream().map(MemberCourseSummary::courseId).toList());
        var summary = catalog.get(0);
        assertEquals("Gym", summary.facilityName());
        assertEquals("System Administrator", summary.coachName());
        assertEquals(Set.of(DayOfWeek.MONDAY), summary.days());
        assertEquals(2800, summary.monthlyFeeCents());
        assertEquals(1, summary.sessionHours());
        service.signUp(1, beta); // inclusive end date, after course start
        service.joinWaitingList(2, beta);
        reject("courseEnrollment.course.ended", () -> service.signUp(1, ended));
        reject("courseEnrollment.course.ended", () -> service.joinWaitingList(2, ended));
        CourseEnrollmentService tomorrow = new CourseEnrollmentServiceImpl(executor, Clock.offset(CLOCK, Duration.ofDays(1)));
        assertEquals(CourseParticipation.ENROLLED, tomorrow.signUp(1, beta).participation());
        assertEquals(OptionalInt.of(1), tomorrow.joinWaitingList(2, beta).waitingPosition());
        assertEquals(1, tomorrow.quit(1, beta).freePlaces());
        assertTrue(work.forEnrollments().findActive(2, beta).isEmpty());
        assertTrue(work.forEnrollments().findWaiting(2, beta).isPresent());
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void invalidIdsAndQuitWithoutHistoryReportBusinessCodes(boolean sql) throws Exception {
        setup(sql);
        reject("courseEnrollment.member.notFound", () -> service.listAvailable(999));
        reject("courseEnrollment.member.notFound", () -> service.signUp(999, courseId));
        reject("courseEnrollment.course.notFound", () -> service.signUp(1, -1));
        reject("courseEnrollment.course.notFound", () -> service.joinWaitingList(1, 999));
        reject("courseEnrollment.course.notFound", () -> service.quit(1, 999));
        reject("courseEnrollment.notEnrolled", () -> service.quit(1, courseId));
    }

    @Test void promotionFailureRollsBackCancellationAndSkippedQueueEntries() throws Exception {
        setup(true);
        service.signUp(1, courseId);
        service.joinWaitingList(2, courseId);
        service.joinWaitingList(3, courseId);
        deactivate(2);
        try (var statement = connection.createStatement()) {
            statement.execute("CREATE TRIGGER fail_promotion BEFORE INSERT ON Enrollments "
                    + "WHEN NEW.memberId = 3 BEGIN SELECT RAISE(ABORT, 'promotion failed'); END");
        }
        assertThrows(PersistenceException.class, () -> service.quit(1, courseId));
        assertTrue(work.forEnrollments().findActive(1, courseId).isPresent());
        assertEquals(List.of(2L, 3L), work.forEnrollments().listWaiting(courseId).stream().map(CourseWaitingEntry::getMemberId).toList());
        assertTrue(work.forEnrollments().findHistory(3, courseId).isEmpty());
        try (var statement = connection.createStatement()) { statement.execute("DROP TRIGGER fail_promotion"); }
        assertEquals(0, service.quit(1, courseId).freePlaces());
        assertTrue(work.forEnrollments().findActive(3, courseId).isPresent());
    }

    @Test void promotionSkipsMissingMemberships() throws Exception {
        setup(false); // SQL foreign keys forbid missing membership rows
        service.signUp(1, courseId);
        work.forEnrollments().addWaiting(new CourseWaitingEntry(0, 999, courseId, TODAY));
        service.joinWaitingList(2, courseId);
        service.quit(1, courseId);
        assertTrue(work.forEnrollments().findActive(2, courseId).isPresent());
        assertTrue(work.forEnrollments().listWaiting(courseId).isEmpty());
    }

    @Test void concurrentSignupCannotOverbookLastPlace() throws Exception {
        setup(true);
        Object second = race(new SignUpForCourse(1, courseId, CLOCK), () -> service.signUp(2, courseId));
        assertInstanceOf(BusinessException.class, second);
        assertEquals("courseEnrollment.course.full", code((BusinessException) second));
        assertEquals(2, work.forEnrollments().countActive(courseId));
        assertTrue(work.forEnrollments().findHistory(2, courseId).isEmpty());
    }

    @Test void concurrentDuplicateSignupAndQueueJoinAreIdempotent() throws Exception {
        setup(true);
        assertInstanceOf(MemberCourseSummary.class,
                race(new SignUpForCourse(1, courseId, CLOCK), () -> service.signUp(1, courseId)));
        assertEquals(1, work.forEnrollments().findHistory(1, courseId).size());
        assertInstanceOf(MemberCourseSummary.class,
                race(new JoinCourseWaitingList(2, courseId, CLOCK), () -> service.joinWaitingList(2, courseId)));
        assertEquals(1, work.forEnrollments().listWaiting(courseId).size());
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void cancellationAndNewcomerNeverBypassQueueInEitherWriterOrder(boolean cancelFirst) throws Exception {
        setup(true);
        service.signUp(1, courseId);
        service.joinWaitingList(2, courseId);
        Object result;
        if (cancelFirst) {
            result = race(new QuitCourse(1, courseId, CLOCK), () -> service.signUp(3, courseId));
            assertInstanceOf(BusinessException.class, result);
        } else {
            result = race(new SignUpForCourse(3, courseId, CLOCK), () -> service.quit(1, courseId));
            assertInstanceOf(MemberCourseSummary.class, result);
        }
        assertTrue(work.forEnrollments().findActive(2, courseId).isPresent());
        assertTrue(work.forEnrollments().findHistory(3, courseId).isEmpty());
        assertEquals(2, work.forEnrollments().countActive(courseId));
        assertTrue(work.forEnrollments().listWaiting(courseId).isEmpty());
    }

    @Test void busyTimeoutDoesNotRunCommandOrLeavePartialWrites() throws Exception {
        setup(true);
        try (var blocker = database.getConnection(); var statement = blocker.createStatement()) {
            statement.execute("BEGIN IMMEDIATE");
            try {
                assertThrows(PersistenceException.class, () -> service.signUp(1, courseId));
                assertTrue(work.forEnrollments().findHistory(1, courseId).isEmpty());
            } finally { statement.execute("ROLLBACK"); }
        }
        assertEquals(CourseParticipation.ENROLLED, service.signUp(1, courseId).participation());
    }

    @Test void signupAfterConcurrentCancellationClaimsTheFreedPlace() throws Exception {
        setup(true);
        service.signUp(1, courseId);
        Object result = race(new QuitCourse(1, courseId, CLOCK), () -> service.signUp(2, courseId));
        assertInstanceOf(MemberCourseSummary.class, result);
        assertEquals(CourseParticipation.ENROLLED, ((MemberCourseSummary) result).participation());
        assertEquals(2, work.forEnrollments().countActive(courseId));
    }

    @Test void waitingRequestAfterConcurrentCancellationMustOfferSignup() throws Exception {
        setup(true);
        service.signUp(1, courseId);
        Object result = race(new QuitCourse(1, courseId, CLOCK), () -> service.joinWaitingList(2, courseId));
        assertInstanceOf(BusinessException.class, result);
        assertEquals("courseEnrollment.course.hasPlaces", code((BusinessException) result));
        assertTrue(work.forEnrollments().findHistory(2, courseId).isEmpty());
        assertTrue(work.forEnrollments().findWaiting(2, courseId).isEmpty());
    }

    @Test void concurrentQuitRetryPromotesOnlyOneMember() throws Exception {
        setup(true);
        service.signUp(1, courseId);
        service.joinWaitingList(2, courseId);
        service.joinWaitingList(3, courseId);
        assertInstanceOf(MemberCourseSummary.class,
                race(new QuitCourse(1, courseId, CLOCK), () -> service.quit(1, courseId)));
        assertTrue(work.forEnrollments().findActive(2, courseId).isPresent());
        assertTrue(work.forEnrollments().findActive(3, courseId).isEmpty());
        assertEquals(OptionalInt.of(1), work.forEnrollments().waitingPosition(3, courseId));
    }

    @Test void commandsDeclareSelfOwnershipPermissionsAndWriteReservation() {
        var list = new ListMemberCourses(7, CLOCK);
        assertEquals(Owner.fromMemberId(7), list.owner());
        assertEquals(Permission.VIEW_MEMBER_COURSES, list.getClass().getAnnotation(RequiresPermission.class).value()[0]);
        for (var command : List.of(new SignUpForCourse(7, 1, CLOCK), new JoinCourseWaitingList(7, 1, CLOCK), new QuitCourse(7, 1, CLOCK))) {
            assertInstanceOf(WriteCommand.class, command);
            assertEquals(Owner.fromMemberId(7), ((RequiresSelf) command).owner());
            assertEquals(Permission.MANAGE_OWN_COURSE_ENROLLMENTS,
                    command.getClass().getAnnotation(RequiresPermission.class).value()[0]);
        }
    }

    @Test void compositionUsesGuardedExecutorAndRejectsSignedOutCalls() {
        var root = new CompositionRoot(new InMemoryCommandExecutor(new InMemoryUnitOfWork()));
        assertThrows(AccessDeniedException.class, () -> root.courseEnrollments.listAvailable(1));
        assertThrows(AccessDeniedException.class, () -> root.courseEnrollments.signUp(1, 1));
        assertThrows(AccessDeniedException.class, () -> root.courseEnrollments.joinWaitingList(1, 1));
        assertThrows(AccessDeniedException.class, () -> root.courseEnrollments.quit(1, 1));
    }

    /** Hold the first transaction open while a contender opens its own connection. */
    private Object race(WriteCommand<MemberCourseSummary> first, Callable<MemberCourseSummary> second) throws Exception {
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        ExecutorService threads = Executors.newFixedThreadPool(2);
        try {
            Future<?> firstResult = threads.submit(() -> {
                try {
                    return executor.execute((WriteCommand<MemberCourseSummary>) unit -> {
                        MemberCourseSummary result = null;
                        BusinessException rejected = null;
                        try { result = first.execute(unit); }
                        catch (BusinessException error) { rejected = error; }
                        entered.countDown();
                        await(release);
                        if (rejected != null) throw rejected;
                        return result;
                    });
                } catch (BusinessException error) { return error; }
            });
            assertTrue(entered.await(5, TimeUnit.SECONDS), "first writer acquired its reservation");
            observeConnection = new CountDownLatch(1);
            Future<?> contender = threads.submit(() -> {
                try { return second.call(); }
                catch (BusinessException error) { return error; }
            });
            assertTrue(observeConnection.await(5, TimeUnit.SECONDS), "contender opened a separate connection");
            assertThrows(TimeoutException.class, () -> contender.get(150, TimeUnit.MILLISECONDS),
                    "contender must wait for the first writer rather than reading stale state");
            release.countDown();
            Object original = firstResult.get(10, TimeUnit.SECONDS);
            assertTrue(original instanceof MemberCourseSummary || original instanceof BusinessException);
            return contender.get(10, TimeUnit.SECONDS);
        } finally {
            release.countDown();
            observeConnection = null;
            threads.shutdownNow();
            assertTrue(threads.awaitTermination(10, TimeUnit.SECONDS));
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Timed out waiting for test writer");
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(error);
        }
    }

    private long course(String name, LocalDate start, LocalDate end) {
        Course course = new Course(0, 0, name, 2800, 1, 1, start, end, EnumSet.of(DayOfWeek.MONDAY),
                LocalTime.of(9, 0), 1, 2, 1);
        work.forCourses().create(course);
        // Keep one valid existing occupant so every test competes for the last place.
        work.forEnrollments().create(new CourseEnrollment(0, 0, 4, course.getId(), TODAY.minusDays(20), null));
        return course.getId();
    }

    private void deactivate(long memberId) throws SQLException {
        if (memory != null) memory.forMembers().deactivate(memberId);
        else try (var update = connection.prepareStatement("UPDATE Members SET active = 0 WHERE id = ?")) {
            update.setLong(1, memberId);
            update.executeUpdate();
        }
    }

    private static void reject(String expected, org.junit.jupiter.api.function.Executable action) {
        assertEquals(expected, code(assertThrows(BusinessException.class, action)));
    }

    private static String code(BusinessException error) {
        return error.validation().orElseThrow().errors().stream().map(ValidationError::code).findFirst().orElseThrow();
    }
}
