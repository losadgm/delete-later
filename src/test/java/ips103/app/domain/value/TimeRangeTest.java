package ips103.app.domain.value;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalTime;

import org.junit.jupiter.api.Test;

/**
 * Unit tests of the time range the administrator checks.
 */
class TimeRangeTest {
    private static final LocalDate DAY = LocalDate.of(2026, 10, 20);

    @Test
    void isValidWhenItStartsBeforeItEnds() {
        assertTrue(new TimeRange(DAY, LocalTime.of(9, 0), LocalTime.of(12, 0)).validate().isValid());
    }

    @Test
    void isInvalidWhenItEndsAtTheSameTimeItStarts() {
        var result = new TimeRange(DAY, LocalTime.of(9, 0), LocalTime.of(9, 0)).validate();
        assertFalse(result.isValid());
        assertEquals("timeRange.order", result.errors().get(0).code());
    }

    @Test
    void isInvalidWhenItEndsBeforeItStarts() {
        var result = new TimeRange(DAY, LocalTime.of(12, 0), LocalTime.of(9, 0)).validate();
        assertEquals("timeRange.order", result.errors().get(0).code());
    }

    @Test
    void isInvalidWhenSomethingIsMissing() {
        var result = new TimeRange(null, LocalTime.of(9, 0), LocalTime.of(12, 0)).validate();
        assertEquals("timeRange.required", result.errors().get(0).code());
    }
}