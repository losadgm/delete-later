package ips103.app.presentation.swing.timetable;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalTime;

import org.junit.jupiter.api.Test;

/**
 * Unit tests of the timetable geometry.
 */
class TimetableGeometryTest {
    private final TimetableGeometry day = new TimetableGeometry();
    private final TimetableGeometry halfHours = new TimetableGeometry(0, 1439, 30, 0.5);

    @Test
    void coversTheHoursOfAWorkingDay() {
        assertEquals(8 * 60, day.firstMinute());
        assertEquals(20 * 60, day.lastMinute());
    }

    @Test
    void snapsAMinuteToTheClosestStep() {
        assertEquals(420, halfHours.snap(427));
        assertEquals(450, halfHours.snap(436));
        assertEquals(600, day.snap(600));
    }

    @Test
    void snapsTheDefaultGeometryToFiveMinutes() {
        assertEquals(600, day.snap(602));
        assertEquals(605, day.snap(603));
    }

    @Test
    void keepsAMinuteInsideTheAxis() {
        assertEquals(day.firstMinute(), day.clamp(-5));
        assertEquals(day.lastMinute(), day.clamp(1500));
        assertEquals(600, day.clamp(600));
    }

    @Test
    void convertsBetweenMinutesAndPixels() {
        assertEquals(day.firstMinute(), day.minuteAt(day.yOf(day.firstMinute())));
        assertEquals(600, day.minuteAt(day.yOf(600)));
        assertEquals(day.lastMinute(), day.minuteAt(day.yOf(day.lastMinute())));
    }

    @Test
    void keepsTheMinutesTakenFromTheAxisInsideIt() {
        assertEquals(day.firstMinute(), day.minuteAt(-20));
        assertEquals(day.lastMinute(), day.minuteAt(5000));
    }

    @Test
    void keepsThePeriodInsideTheWorkingDay() {
        assertEquals(8 * 60, day.clampStart(8 * 60, 8 * 60));
        assertEquals(8 * 60, day.clampStart(-60, 8 * 60));
        assertEquals(12 * 60, day.clampStart(20 * 60, 8 * 60), "it has to end at 20:00");
    }

    @Test
    void convertsBetweenTimesAndMinutes() {
        LocalTime time = LocalTime.of(8, 30);
        assertEquals(510, day.minutesOf(time));
        assertEquals(time, day.timeOf(510));
    }

    @Test
    void stretchesTheAxisWhenThereIsHeight() {
        int axisHeight = day.minimumHeight() + 200;

        day.fitInto(axisHeight);

        assertEquals(axisHeight, day.height(), "the axis has to fill the height");
        assertEquals(axisHeight, day.yOf(day.lastMinute()), 1, "the working day has to end at the last pixel");
    }

    @Test
    void keepsTheSmallestScaleWhenThereIsNoHeight() {
        day.fitInto(10);

        assertEquals(day.minimumHeight(), day.height());
        assertEquals(0, day.yOf(day.firstMinute()));
        assertEquals(day.lastMinute(), day.minuteAt(day.height()));
    }
}
