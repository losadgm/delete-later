package ips103.app.presentation.swing.timetable;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Component;
import java.time.LocalTime;

import javax.swing.AbstractButton;
import javax.swing.JFormattedTextField;
import javax.swing.JSpinner;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ips103.app.domain.value.WorkdayType;

/**
 * Unit tests of the two times of a work period.
 */
class PeriodDialogTest {
    private WeekTimetableModel model;

    @BeforeEach
    void setUp() {
        model = new WeekTimetableModel();
    }

    @Test
    void movesTheEndWhenTheStartChanges() {
        model.setWorkdayType(WorkdayType.FULL_TIME);
        PeriodDialog.TimePair pair = pair(LocalTime.of(8, 0), LocalTime.of(16, 0));

        pair.startSpinner().setValue(minutesOf(LocalTime.of(10, 0)));

        assertEquals(LocalTime.of(10, 0), pair.start());
        assertEquals(LocalTime.of(18, 0), pair.end());
    }

    @Test
    void movesTheStartWhenTheEndChanges() {
        model.setWorkdayType(WorkdayType.FULL_TIME);
        PeriodDialog.TimePair pair = pair(LocalTime.of(8, 0), LocalTime.of(16, 0));

        pair.endSpinner().setValue(minutesOf(LocalTime.of(18, 0)));

        assertEquals(LocalTime.of(10, 0), pair.start());
        assertEquals(LocalTime.of(18, 0), pair.end());
    }

    @Test
    void keepsThePeriodInsideTheWorkingDayWhenTheEndIsEdited() {
        model.setWorkdayType(WorkdayType.PART_TIME);
        PeriodDialog.TimePair pair = pair(LocalTime.of(8, 0), LocalTime.of(12, 0));

        pair.endSpinner().setValue(minutesOf(LocalTime.of(10, 0)));

        assertEquals(LocalTime.of(8, 0), pair.start(), "the period cannot start before 08:00");
        assertEquals(LocalTime.of(12, 0), pair.end());
    }

    @Test
    void keepsThePeriodInsideTheWorkingDay() {
        model.setWorkdayType(WorkdayType.FULL_TIME);
        PeriodDialog.TimePair pair = pair(LocalTime.of(8, 0), LocalTime.of(16, 0));

        pair.startSpinner().setValue(minutesOf(LocalTime.of(22, 0)));

        assertEquals(LocalTime.of(12, 0), pair.start(), "it has to end at 20:00");
        assertEquals(LocalTime.of(20, 0), pair.end());
    }

    @Test
    void keepsThePeriodAfterTheStartOfTheWorkingDay() {
        model.setWorkdayType(WorkdayType.PART_TIME);
        PeriodDialog.TimePair pair = pair(LocalTime.of(8, 0), LocalTime.of(12, 0));

        pair.endSpinner().setValue(minutesOf(LocalTime.of(1, 0)));

        assertEquals(LocalTime.of(8, 0), pair.start());
        assertEquals(LocalTime.of(12, 0), pair.end());
    }

    @Test
    void movesOneMinuteAtATime() {
        model.setWorkdayType(WorkdayType.FULL_TIME);
        PeriodDialog.TimePair pair = pair(LocalTime.of(8, 0), LocalTime.of(16, 0));

        nextButton(pair.startSpinner()).doClick();

        assertEquals(LocalTime.of(8, 1), pair.start());
        assertEquals(LocalTime.of(16, 1), pair.end());
    }

    @Test
    void acceptsATimeTypedInTheEditor() throws Exception {
        model.setWorkdayType(WorkdayType.FULL_TIME);
        PeriodDialog.TimePair pair = pair(LocalTime.of(8, 0), LocalTime.of(16, 0));

        JFormattedTextField field = ((JSpinner.DefaultEditor) pair.startSpinner().getEditor()).getTextField();
        field.setText("09:30");
        field.commitEdit();

        assertEquals(LocalTime.of(9, 30), pair.start());
        assertEquals(LocalTime.of(17, 30), pair.end());
    }

    private static AbstractButton nextButton(JSpinner spinner) {
        for (Component component : spinner.getComponents())
            if (component instanceof AbstractButton button && "Spinner.nextButton".equals(button.getName()))
                return button;
        throw new AssertionError("the spinner has no next button");
    }

    private PeriodDialog.TimePair pair(LocalTime start, LocalTime end) {
        return new PeriodDialog.TimePair(model, start, end);
    }

    private static int minutesOf(LocalTime time) {
        return time.getHour() * 60 + time.getMinute();
    }
}
