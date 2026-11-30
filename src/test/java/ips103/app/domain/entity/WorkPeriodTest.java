package ips103.app.domain.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.DayOfWeek;
import java.time.LocalTime;

import org.junit.jupiter.api.Test;

import ips103.app.domain.validation.ValidationResult;

/**
 * Unit tests of the work period rules.
 */
class WorkPeriodTest {

    @Test
    void acceptsAPeriodInsideTheWorkingDay() {
        assertTrue(period(LocalTime.of(8, 0), LocalTime.of(16, 0)).validate().isValid());
        assertTrue(period(LocalTime.of(12, 0), LocalTime.of(20, 0)).validate().isValid());
        assertTrue(period(LocalTime.of(8, 0), LocalTime.of(20, 0)).validate().isValid(), "the limits are included");
    }

    @Test
    void rejectsAPeriodThatStartsBeforeTheWorkingDay() {
        ValidationResult result = period(LocalTime.of(7, 59), LocalTime.of(15, 59)).validate();

        assertFalse(result.isValid());
        assertEquals("start", result.errors().get(0).property());
        assertEquals("workPeriod.time.tooEarly", result.errors().get(0).code());
    }

    @Test
    void rejectsAPeriodThatEndsAfterTheWorkingDay() {
        ValidationResult result = period(LocalTime.of(12, 1), LocalTime.of(20, 1)).validate();

        assertFalse(result.isValid());
        assertEquals("end", result.errors().get(0).property());
        assertEquals("workPeriod.time.tooLate", result.errors().get(0).code());
    }

    @Test
    void rejectsAPeriodThatEndsBeforeItsStart() {
        ValidationResult result = period(LocalTime.of(16, 0), LocalTime.of(12, 0)).validate();

        assertFalse(result.isValid());
        assertEquals("end", result.errors().get(0).property());
        assertEquals("workPeriod.time.order", result.errors().get(0).code());
    }

    @Test
    void countsTheHoursOfTheStretch() {
        assertEquals(8, period(LocalTime.of(8, 0), LocalTime.of(16, 0)).durationHours());
        assertEquals(4, period(LocalTime.of(16, 0), LocalTime.of(20, 0)).durationHours());
    }

    private static WorkPeriod period(LocalTime start, LocalTime end) {
        return new WorkPeriod(0, 0, 0, DayOfWeek.MONDAY, start, end);
    }
}
