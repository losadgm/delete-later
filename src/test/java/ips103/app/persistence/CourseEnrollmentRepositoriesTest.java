package ips103.app.persistence;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.EnumSet;
import java.util.List;
import java.util.OptionalInt;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import ips103.app.domain.entity.Course;
import ips103.app.domain.entity.CourseEnrollment;
import ips103.app.domain.entity.CourseWaitingEntry;
import ips103.app.domain.entity.Member;
import ips103.app.domain.value.EnrolledCourse;
import ips103.app.domain.value.Period;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.memory.InMemoryCommandExecutor;
import ips103.app.persistence.memory.InMemoryUnitOfWork;
import ips103.app.persistence.sql.impl.SqlCommandExecutor;
import ips103.app.persistence.sql.impl.SqlCourses;
import ips103.app.persistence.sql.impl.SqlEnrollments;
import ips103.app.persistence.sql.impl.SqlMembers;
import ips103.app.persistence.sql.impl.utils.Database;
import ips103.app.service.CommandExecutor;
import ips103.app.service.exceptions.BusinessException;

/** The same behavioral contract runs against SQL and the service-test stores. */
class CourseEnrollmentRepositoriesTest {
    @TempDir Path temporary;
    private Connection connection;
    private Database database;
    private Courses courses;
    private Enrollments enrollments;
    private CommandExecutor executor;

    @AfterEach void close() throws Exception { if (connection != null) connection.close(); }

    private void setup(boolean sql) throws Exception {
        if (!sql) {
            var work = new InMemoryUnitOfWork();
            courses = work.forCourses();
            enrollments = work.forEnrollments();
            executor = new InMemoryCommandExecutor(work);
            return;
        }
        String url = "jdbc:sqlite:" + temporary.resolve("repositories.db");
        database = new Database() {
            @Override public Connection getConnection() {
                try {
                    Connection opened = DriverManager.getConnection(url);
                    try (var statement = opened.createStatement()) { statement.execute("PRAGMA foreign_keys=ON"); }
                    return opened;
                } catch (SQLException e) { throw new PersistenceException("Cannot open test database", e); }
            }
        };
        database.createDatabase();
        database.loadData();
        connection = database.getConnection();
        courses = new SqlCourses(connection);
        enrollments = new SqlEnrollments(connection);
        executor = new SqlCommandExecutor(database);
        for (int i = 1; i <= 3; i++) {
            Member member = new Member();
            member.setNif("member-" + i);
            member.setName("Member " + i);
            member.setSurname("Test");
            member.setEmail("member" + i + "@example.com");
            member.setAddressLine1("Test address");
            assertEquals(i, new SqlMembers(connection).save(member).getId());
        }
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void retainsHistoryAndCancelsOnlyTheExpectedActiveVersion(boolean sql) throws Exception {
        setup(sql);
        Course course = course("Yoga", "2026-01-01", "2026-03-31");
        CourseEnrollment first = enroll(1, course.getId(), "2026-01-05");
        assertTrue(first.getId() > 0);
        assertEquals(1, first.getVersion());
        assertEquals(1, enrollments.countActive(course.getId()));
        assertFalse(enrollments.cancel(first.getId(), 9, date("2026-01-10")));
        assertTrue(enrollments.cancel(first.getId(), 1, date("2026-01-10")));
        assertFalse(enrollments.cancel(first.getId(), 1, date("2026-01-11")));
        assertTrue(enrollments.findActive(1, course.getId()).isEmpty());
        assertEquals(0, enrollments.countActive(course.getId()));

        CourseEnrollment second = enroll(1, course.getId(), "2026-02-01");
        var history = enrollments.findHistory(1, course.getId());
        assertEquals(List.of(first.getId(), second.getId()), history.stream().map(CourseEnrollment::getId).toList());
        assertEquals(date("2026-01-10"), history.get(0).getCancelledOn());
        assertEquals(2, history.get(0).getVersion());
        assertEquals(second, enrollments.findActive(1, course.getId()).orElseThrow());
        history.get(1).setCancelledOn(date("2026-02-02"));
        assertNull(enrollments.findActive(1, course.getId()).orElseThrow().getCancelledOn());
        assertTrue(enrollments.findHistory(3, course.getId()).isEmpty());
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void rejectsDuplicateActiveMembershipAndInvalidCancellationDates(boolean sql) throws Exception {
        setup(sql);
        Course course = course("Yoga", "2026-01-01", "2026-03-31");
        CourseEnrollment episode = enroll(1, course.getId(), "2026-01-05");
        assertThrows(Exception.class, () -> enroll(1, course.getId(), "2026-01-06"));
        assertThrows(Exception.class, () -> enrollments.cancel(episode.getId(), 1, date("2026-01-04")));
        assertEquals(1, enrollments.countActive(course.getId()));
        assertNull(enrollments.findActive(1, course.getId()).orElseThrow().getCancelledOn());
        assertFalse(enrollments.cancel(999, 1, date("2026-01-06")));
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void queueOrderAndPositionsUseIdsWithinEachCourseAndDoNotReuseDeletedIds(boolean sql) throws Exception {
        setup(sql);
        long yoga = course("Yoga", "2026-01-01", "2026-03-31").getId();
        long padel = course("Padel", "2026-01-01", "2026-03-31").getId();
        CourseWaitingEntry first = waitFor(1, yoga, "2026-01-10");
        waitFor(3, padel, "2026-01-01");
        CourseWaitingEntry second = waitFor(2, yoga, "2026-01-01");
        assertEquals(List.of(first, second), enrollments.listWaiting(yoga));
        assertEquals(OptionalInt.of(2), enrollments.waitingPosition(2, yoga));
        assertEquals(OptionalInt.of(1), enrollments.waitingPosition(3, padel));
        assertEquals(OptionalInt.empty(), enrollments.waitingPosition(3, yoga));
        assertThrows(Exception.class, () -> waitFor(1, yoga, "2026-01-20"));
        assertEquals(first, enrollments.findWaiting(1, yoga).orElseThrow());
        assertTrue(enrollments.removeWaiting(first.getId()));
        assertFalse(enrollments.removeWaiting(first.getId()));
        assertEquals(OptionalInt.of(1), enrollments.waitingPosition(2, yoga));
        assertTrue(enrollments.removeWaiting(second.getId()));
        assertTrue(enrollments.findWaiting(1, yoga).isEmpty());
        CourseWaitingEntry rejoined = waitFor(1, yoga, "2026-01-20");
        assertTrue(rejoined.getId() > second.getId());
        rejoined.setMemberId(99);
        assertEquals(1, enrollments.listWaiting(yoga).get(0).getMemberId());
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void billingUsesInclusiveCommonDatesAndDeduplicatesRejoiningWithinAMonth(boolean sql) throws Exception {
        setup(sql);
        long yoga = course("Yoga", "2026-01-01", "2026-03-31").getId();
        CourseEnrollment first = enroll(1, yoga, "2025-12-31");
        assertTrue(enrollments.cancel(first.getId(), 1, date("2026-01-01")));
        CourseEnrollment rejoined = enroll(1, yoga, "2026-01-15");
        assertTrue(enrollments.cancel(rejoined.getId(), 1, date("2026-01-15")));
        waitFor(2, yoga, "2026-01-01");
        assertEquals(List.of(new EnrolledCourse(1, "Yoga", 2800)),
                enrollments.findToPay(Period.ofMonth(YearMonth.of(2026, 1))));
        assertTrue(enrollments.findToPay(Period.ofMonth(YearMonth.of(2026, 2))).isEmpty());
        assertTrue(enrollments.findToPay(Period.ofMonth(YearMonth.of(2025, 12))).isEmpty());

        long future = course("Future", "2026-02-01", "2026-03-31").getId();
        CourseEnrollment cancelledBeforeStart = enroll(3, future, "2026-01-20");
        enrollments.cancel(cancelledBeforeStart.getId(), 1, date("2026-01-21"));
        assertTrue(enrollments.findToPay(Period.ofMonth(YearMonth.of(2026, 2))).isEmpty());
        enroll(2, future, "2026-03-31");
        assertEquals(List.of(new EnrolledCourse(2, "Future", 2800)),
                enrollments.findToPay(Period.ofMonth(YearMonth.of(2026, 3))));
        assertTrue(enrollments.findToPay(Period.ofMonth(YearMonth.of(2026, 4))).isEmpty());
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void catalogIncludesTodayAndFutureAndLoadsWeekdaysAndEndedCoursesById(boolean sql) throws Exception {
        setup(sql);
        Course ended = course("Ended", "2025-01-01", "2026-01-30");
        Course beta = course("Beta", "2026-01-01", "2026-01-31");
        Course alpha = course("Alpha", "2026-01-01", "2026-02-28");
        Course future = course("Future", "2026-02-01", "2026-03-31");
        var available = courses.findAvailable(date("2026-01-31"));
        assertEquals(List.of(alpha.getId(), beta.getId(), future.getId()),
                available.stream().map(Course::getId).toList());
        assertEquals(alpha.getDays(), available.get(0).getDays());
        assertEquals(ended, courses.findById(ended.getId()).orElseThrow());
        assertTrue(courses.findById(999).isEmpty());
        available.get(0).getDays().clear();
        assertFalse(courses.findById(alpha.getId()).orElseThrow().getDays().isEmpty());
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void failedTransactionRestoresHistoryQueueAndCoursesTogether(boolean sql) throws Exception {
        setup(sql);
        Course course = course("Yoga", "2026-01-01", "2026-03-31");
        CourseEnrollment episode = enroll(1, course.getId(), "2026-01-01");
        CourseWaitingEntry first = waitFor(2, course.getId(), "2026-01-02");
        assertThrows(BusinessException.class, () -> executor.execute(work -> {
            work.forEnrollments().cancel(episode.getId(), 1, date("2026-01-05"));
            work.forEnrollments().removeWaiting(first.getId());
            work.forEnrollments().create(new CourseEnrollment(0, 0, 2, course.getId(), date("2026-01-05"), null));
            work.forEnrollments().addWaiting(new CourseWaitingEntry(0, 3, course.getId(), date("2026-01-05")));
            Course changed = work.forCourses().findById(course.getId()).orElseThrow();
            changed.setId(0);
            changed.setName("Rollback course");
            work.forCourses().create(changed);
            throw new BusinessException("Simulated promotion failure");
        }));
        assertEquals(episode, enrollments.findActive(1, course.getId()).orElseThrow());
        assertTrue(enrollments.findHistory(2, course.getId()).isEmpty());
        assertEquals(List.of(first), enrollments.listWaiting(course.getId()));
        assertEquals(1, courses.findAvailable(date("2026-01-05")).size());
    }

    @Test void sqlStorageSurvivesNewConnectionsAndEnforcesForeignKeys() throws Exception {
        setup(true);
        long courseId = course("Yoga", "2026-01-01", "2026-03-31").getId();
        CourseEnrollment episode = enroll(1, courseId, "2026-01-01");
        CourseWaitingEntry entry = waitFor(2, courseId, "2026-01-02");
        connection.close();
        connection = database.getConnection();
        enrollments = new SqlEnrollments(connection);
        assertEquals(episode, enrollments.findActive(1, courseId).orElseThrow());
        assertEquals(entry, enrollments.findWaiting(2, courseId).orElseThrow());
        assertEquals(OptionalInt.of(1), enrollments.waitingPosition(2, courseId));
        assertThrows(SQLException.class, () -> enroll(999, courseId, "2026-01-03"));
        assertThrows(SQLException.class, () -> waitFor(3, 999, "2026-01-03"));
        database.createDatabase(); // populated child tables must not prevent reset
    }

    private Course course(String name, String from, String to) {
        Course course = new Course(0, 0, name, 2800, 1, 1, date(from), date(to),
                EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY), LocalTime.of(9, 0), 1, 10, 3);
        courses.create(course);
        return course;
    }

    private CourseEnrollment enroll(long memberId, long courseId, String on) {
        CourseEnrollment episode = new CourseEnrollment(0, 0, memberId, courseId, date(on), null);
        enrollments.create(episode);
        return episode;
    }

    private CourseWaitingEntry waitFor(long memberId, long courseId, String on) {
        CourseWaitingEntry entry = new CourseWaitingEntry(0, memberId, courseId, date(on));
        enrollments.addWaiting(entry);
        return entry;
    }

    private static LocalDate date(String value) { return LocalDate.parse(value); }
}
