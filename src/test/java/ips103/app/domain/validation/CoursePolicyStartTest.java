package ips103.app.domain.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Unit tests of the rule that a course does not start in the past.
 */
class CoursePolicyStartTest {
    /** A Monday at noon. */
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 16, 12, 0);
    private static final LocalDate TODAY = NOW.toLocalDate();

    @Test
    void acceptsACourseThatStartsAfterToday() {
        assertTrue(CoursePolicy.validateStart(TODAY.plusDays(1), LocalTime.of(9, 0), NOW).isValid());
    }

    @Test
    void rejectsACourseThatStartedYesterday() {
        assertEquals(List.of("course.startDate.past"),
                codes(CoursePolicy.validateStart(TODAY.minusDays(1), LocalTime.of(18, 0), NOW)));
    }

    @Test
    void acceptsACourseThatStartsTodayLater() {
        assertTrue(CoursePolicy.validateStart(TODAY, LocalTime.of(13, 0), NOW).isValid());
    }

    @Test
    void rejectsACourseThatStartsTodayEarlier() {
        assertEquals(List.of("course.sessionStart.past"),
                codes(CoursePolicy.validateStart(TODAY, LocalTime.of(11, 0), NOW)));
    }

    @Test
    void rejectsACourseThatStartsTodayAtThisVeryHour() {
        assertEquals(List.of("course.sessionStart.past"),
                codes(CoursePolicy.validateStart(TODAY, LocalTime.of(12, 0), NOW)));
    }

    @Test
    void leavesAMissingDateToTheOtherRules() {
        assertTrue(CoursePolicy.validateStart(null, null, NOW).isValid());
    }

    private static List<String> codes(ValidationResult result) {
        return result.errors().stream().map(ValidationError::code).toList();
    }
}