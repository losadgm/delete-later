package ips103.app.domain.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import ips103.app.domain.entity.Course;

/**
 * Unit tests of the rules of a course.
 */
class CoursePolicyTest {
    /** A Tuesday. */
    private static final LocalDate START = LocalDate.of(2026, 12, 1);
    private static final LocalTime NINE = LocalTime.of(9, 0);

    // ---------------------------------------------------------------- The whole course

    @Test
    void acceptsACompleteCourse() {
        assertTrue(CoursePolicy.validate(course()).isValid());
    }

    @Test
    void requiresANameAFacilityAndACoach() {
        Course course = course();
        course.setName("  ");
        course.setFacilityId(0);
        course.setCoachId(0);

        assertEquals(List.of("course.name.required", "course.facility.required", "course.coach.required"),
                codes(CoursePolicy.validate(course)));
    }

    @Test
    void requiresAMonthlyFeeAboveZero() {
        Course course = course();
        course.setMonthlyFeeCents(0);

        assertEquals(List.of("course.fee.required"), codes(CoursePolicy.validate(course)));
    }

    @Test
    void requiresACapacity() {
        Course course = course();
        course.setCapacity(0);

        assertEquals(List.of("course.capacity.required"), codes(CoursePolicy.validate(course)));
    }

    @Test
    void rejectsAQuorumThatIsNotBelowTheCapacity() {
        Course course = course();
        course.setCapacity(10);
        course.setQuorum(10);

        assertEquals(List.of("course.quorum.belowCapacity"), codes(CoursePolicy.validate(course)));
    }

    @Test
    void acceptsAQuorumJustBelowTheCapacity() {
        Course course = course();
        course.setCapacity(10);
        course.setQuorum(9);

        assertTrue(CoursePolicy.validate(course).isValid());
    }

    @Test
    void acceptsASingleDayCourseOnItsOwnDay() {
        Course course = course();
        course.setEndDate(START);
        course.setDays(EnumSet.of(DayOfWeek.TUESDAY));

        assertTrue(CoursePolicy.validate(course).isValid());
    }

    @Test
    void rejectsADayThatNeverFallsBetweenTheDates() {
        Course course = course();
        course.setEndDate(START.plusDays(1));
        course.setDays(EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY));

        assertEquals(List.of("course.days.outOfDates"), codes(CoursePolicy.validate(course)));
    }

    // ---------------------------------------------------------------- Dates

    @Test
    void acceptsACourseThatEndsAfterItStarts() {
        assertTrue(CoursePolicy.validateDates(START, START.plusMonths(3)).isValid());
    }

    @Test
    void acceptsACourseOfASingleDay() {
        assertTrue(CoursePolicy.validateDates(START, START).isValid());
    }

    @Test
    void rejectsACourseThatEndsBeforeItStarts() {
        assertEquals(List.of("course.endDate.beforeStart"),
                codes(CoursePolicy.validateDates(START, START.minusDays(1))));
    }

    @Test
    void requiresBothDates() {
        assertEquals(List.of("course.startDate.required", "course.endDate.required"),
                codes(CoursePolicy.validateDates(null, null)));
    }

    // ---------------------------------------------------------------- Days

    @Test
    void acceptsSomeDaysOfTheWeek() {
        assertTrue(CoursePolicy.validateDays(EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY)).isValid());
    }

    @Test
    void requiresAtLeastOneDay() {
        assertEquals(List.of("course.days.required"),
                codes(CoursePolicy.validateDays(EnumSet.noneOf(DayOfWeek.class))));
    }

    @Test
    void rejectsADayTheClubIsClosed() {
        assertEquals(List.of("course.days.closed"),
                codes(CoursePolicy.validateDays(EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.SUNDAY))));
    }

    @Test
    void findsEveryDayOfTheWeekInAWeekOrMore() {
        assertTrue(CoursePolicy.everyDayFallsBetween(
                EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.SATURDAY), START, START.plusDays(6)));
    }

    // ---------------------------------------------------------------- Sessions

    @ParameterizedTest
    @ValueSource(ints = { 1, 2 })
    void acceptsASessionOfOneOrTwoHoursOnTheHour(int hours) {
        assertTrue(CoursePolicy.validateSession(NINE, hours).isValid());
    }

    @ParameterizedTest
    @ValueSource(ints = { -1, 0, 3 })
    void rejectsASessionOfAnyOtherLength(int hours) {
        assertEquals(List.of("course.sessionHours.range"), codes(CoursePolicy.validateSession(NINE, hours)));
    }

    @Test
    void rejectsASessionThatDoesNotStartOnTheHour() {
        assertEquals(List.of("course.sessionStart.onTheHour"),
                codes(CoursePolicy.validateSession(LocalTime.of(9, 30), 1)));
    }

    @Test
    void requiresTheStartOfTheSession() {
        assertEquals(List.of("course.sessionStart.required"), codes(CoursePolicy.validateSession(null, 1)));
    }

    @Test
    void acceptsASessionThatEndsWhenTheClubCloses() {
        assertTrue(CoursePolicy.validateSession(LocalTime.of(18, 0), 2).isValid());
    }

    @Test
    void rejectsASessionBeforeTheClubOpens() {
        assertEquals(List.of("course.sessionStart.closed"),
                codes(CoursePolicy.validateSession(LocalTime.of(7, 0), 1)));
    }

    @Test
    void rejectsASessionThatEndsAfterTheClubCloses() {
        assertEquals(List.of("course.sessionStart.closed"),
                codes(CoursePolicy.validateSession(LocalTime.of(19, 0), 2)));
    }

    @Test
    void rejectsASessionLateAtNight() {
        assertEquals(List.of("course.sessionStart.closed"),
                codes(CoursePolicy.validateSession(LocalTime.of(23, 0), 2)));
    }

    // ---------------------------------------------------------------- Helpers

    private static Course course() {
        Course course = new Course();
        course.setName("Yoga");
        course.setMonthlyFeeCents(2800);
        course.setFacilityId(1);
        course.setCoachId(1);
        course.setStartDate(START);
        course.setEndDate(START.plusMonths(3));
        course.setDays(EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY));
        course.setSessionStart(NINE);
        course.setSessionHours(1);
        course.setCapacity(10);
        course.setQuorum(3);
        return course;
    }

    private static List<String> codes(ValidationResult result) {
        return result.errors().stream().map(ValidationError::code).toList();
    }
}