package ips103.app.service.course;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.OptionalInt;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import ips103.app.CompositionRoot;
import ips103.app.domain.validation.ValidationError;
import ips103.app.domain.value.CourseParticipation;
import ips103.app.domain.value.MemberCourseSummary;
import ips103.app.persistence.sql.impl.SqlEnrollments;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.testing.CourseEnrollmentDemoFixture;

/** Replays the user story with real demo accounts, guards, SQLite files and application clocks. */
class CourseEnrollmentAcceptanceTest {
    @TempDir Path temporary;

    @Test void demoOffersAllFourStatesAndThreePersistentQueuePositions() throws Exception {
        var demo = CourseEnrollmentDemoFixture.create(temporary.resolve("demo.db"));
        var member = demo.root("member1");
        assertNotEquals(1, member.session.memberId().orElseThrow(), "fixture IDs intentionally differ from account suffixes");
        assertEquals(List.of("Aqua Zumba", "Badminton", "Circuit training", "Mobility"),
                member.courseEnrollments.listAvailable(member.session.memberId().orElseThrow()).stream()
                        .limit(4).map(MemberCourseSummary::name).toList());
        assertEquals(CourseParticipation.WAITING, row(member, "Aqua Zumba").participation());
        assertEquals(5, row(member, "Badminton").freePlaces());
        assertEquals(CourseParticipation.NONE, row(member, "Circuit training").participation());
        assertEquals(0, row(member, "Circuit training").freePlaces());
        assertEquals(CourseParticipation.ENROLLED, row(member, "Mobility").participation());
        for (int iteration = 0; iteration < 2; iteration++) {
            demo = demo.reopen();
            assertEquals(OptionalInt.of(1), row(demo.root("member5"), "Aqua Zumba").waitingPosition());
            assertEquals(OptionalInt.of(2), row(demo.root("member1"), "Aqua Zumba").waitingPosition());
            assertEquals(OptionalInt.of(3), row(demo.root("employee1"), "Aqua Zumba").waitingPosition());
        }
        try (var connection = demo.database.getConnection(); var statement = connection.createStatement()) {
            try (var rows = statement.executeQuery("PRAGMA foreign_key_check")) { assertFalse(rows.next()); }
            try (var rows = statement.executeQuery("SELECT count(*) FROM Courses c WHERE "
                    + "(SELECT count(*) FROM Enrollments e WHERE e.courseId=c.id AND e.cancelledOn IS NULL)>c.capacity")) {
                assertTrue(rows.next()); assertEquals(0, rows.getInt(1));
            }
        }
    }

    @Test void signupAndQuitWithoutQueueChangeOnePlaceAndSurviveRestart() throws Exception {
        var demo = CourseEnrollmentDemoFixture.create(temporary.resolve("signup.db"));
        var root = demo.root("member1");
        long member = root.session.memberId().orElseThrow();
        long course = row(root, "Badminton").courseId();
        assertEquals(4, root.courseEnrollments.signUp(member, course).freePlaces());
        assertEquals(4, root.courseEnrollments.signUp(member, course).freePlaces());
        root = demo.reopen().root("member1");
        assertEquals(CourseParticipation.ENROLLED, row(root, "Badminton").participation());
        assertEquals(5, root.courseEnrollments.quit(member, course).freePlaces());
        assertEquals(5, root.courseEnrollments.quit(member, course).freePlaces());
        assertEquals(CourseParticipation.NONE, row(demo.reopen().root("member1"), "Badminton").participation());
        try (var connection = demo.database.getConnection()) {
            var history = new SqlEnrollments(connection).findHistory(member, course);
            assertEquals(1, history.size());
            assertEquals(LocalDate.of(2026, 11, 28), history.get(0).getCancelledOn());
        }
    }

    @Test void fullCourseRejectsSignupAndQueueJoinRetainsItsPositionAfterRestart() throws Exception {
        var demo = CourseEnrollmentDemoFixture.create(temporary.resolve("waiting.db"));
        var root = demo.root("member1");
        long member = root.session.memberId().orElseThrow();
        long course = row(root, "Circuit training").courseId();
        BusinessException rejected = assertThrows(BusinessException.class, () -> root.courseEnrollments.signUp(member, course));
        assertEquals(List.of("courseEnrollment.course.full"), rejected.validation().orElseThrow().errors().stream()
                .map(ValidationError::code).toList());
        assertEquals(OptionalInt.of(1), root.courseEnrollments.joinWaitingList(member, course).waitingPosition());
        assertEquals(OptionalInt.of(1), root.courseEnrollments.joinWaitingList(member, course).waitingPosition());
        var restarted = demo.reopen().root("member1");
        assertEquals(CourseParticipation.WAITING, row(restarted, "Circuit training").participation());
        assertEquals(OptionalInt.of(1), row(restarted, "Circuit training").waitingPosition());
        try (var connection = demo.database.getConnection()) {
            assertTrue(new SqlEnrollments(connection).findHistory(member, course).isEmpty(), "waiting creates no billable episode");
        }
    }

    @Test void quittingPromotesInFifoOrderAndRecomputesPositionsAcrossRestarts() throws Exception {
        var demo = CourseEnrollmentDemoFixture.create(temporary.resolve("promotion.db"));
        long aqua = row(demo.root("member1"), "Aqua Zumba").courseId();
        var firstQuitter = demo.root("member2");
        long quitter = firstQuitter.session.memberId().orElseThrow();
        assertEquals(0, firstQuitter.courseEnrollments.quit(quitter, aqua).freePlaces());
        demo = demo.reopen();
        assertEquals(CourseParticipation.ENROLLED, row(demo.root("member5"), "Aqua Zumba").participation());
        assertEquals(OptionalInt.of(1), row(demo.root("member1"), "Aqua Zumba").waitingPosition());
        assertEquals(OptionalInt.of(2), row(demo.root("employee1"), "Aqua Zumba").waitingPosition());
        firstQuitter.courseEnrollments.quit(quitter, aqua); // retry must not promote anyone else
        assertEquals(OptionalInt.of(1), row(demo.root("member1"), "Aqua Zumba").waitingPosition());
        var secondQuitter = demo.root("member3");
        secondQuitter.courseEnrollments.quit(secondQuitter.session.memberId().orElseThrow(), aqua);
        demo = demo.reopen();
        var member1 = demo.root("member1");
        assertEquals(CourseParticipation.ENROLLED, row(member1, "Aqua Zumba").participation());
        assertEquals(OptionalInt.of(1), row(demo.root("employee1"), "Aqua Zumba").waitingPosition());
        var thirdQuitter = demo.root("member5");
        thirdQuitter.courseEnrollments.quit(thirdQuitter.session.memberId().orElseThrow(), aqua);
        demo = demo.reopen();
        var staff = demo.root("employee1");
        assertEquals(CourseParticipation.ENROLLED, row(staff, "Aqua Zumba").participation());
        try (var connection = demo.database.getConnection()) {
            var enrollments = new SqlEnrollments(connection);
            assertEquals(3, enrollments.countActive(aqua));
            assertTrue(enrollments.listWaiting(aqua).isEmpty());
            assertEquals(LocalDate.of(2026, 11, 28), enrollments.findActive(
                    staff.session.memberId().orElseThrow(), aqua).orElseThrow().getEnrolledOn());
            assertEquals(LocalDate.of(2026, 11, 28), enrollments.findActive(
                    member1.session.memberId().orElseThrow(), aqua).orElseThrow().getEnrolledOn());
        }
    }

    private static MemberCourseSummary row(CompositionRoot root, String name) throws BusinessException {
        return root.courseEnrollments.listAvailable(root.session.memberId().orElseThrow()).stream()
                .filter(course -> course.name().equals(name)).findFirst().orElseThrow();
    }
}
