package ips103.app.presentation.swing.employee.form;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.entity.WorkPeriod;
import ips103.app.domain.validation.ValidationError;
import ips103.app.domain.value.WorkdayType;

/**
 * Unit tests of the state of the create and edit employee window.
 */
class EmployeeFormViewModelTest {
    private static final List<DayOfWeek> WORKED_DAYS = List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY);

    @Test
    void marksTheDaysThatTheValidationFoundWrong() {
        EmployeeFormViewModel model = new EmployeeFormViewModel(employee(), schedule());

        model.markErrors(List.of(
                new ValidationError("periods[1].end", "schedule.hours.perDay"),
                new ValidationError("name", "employee.name.required")));

        assertTrue(model.timetable().hasError(DayOfWeek.TUESDAY));
        assertFalse(model.timetable().hasError(DayOfWeek.MONDAY));
        assertTrue(model.timetable().hasWeekError(), "the timetable of the week is wrong");
    }

    private static Employee employee() {
        Employee employee = new Employee();
        employee.setId(7);
        employee.setVersion(2);
        employee.setNif("12345678Z");
        employee.setName("Ada");
        employee.setSurname("Lovelace");
        employee.setEmail("ada@example.com");
        employee.setAddressLine1("Baker Street 221B");
        employee.setAddressLine2("Flat 2");
        return employee;
    }

    private static Schedule schedule() {
        Schedule schedule = new Schedule();
        schedule.setId(9);
        schedule.setVersion(3);
        schedule.setWorkdayType(WorkdayType.PART_TIME);
        List<WorkPeriod> periods = new ArrayList<>();
        for (DayOfWeek day : WORKED_DAYS)
            periods.add(new WorkPeriod(1, 1, 9, day, LocalTime.of(8, 0), LocalTime.of(12, 0)));
        schedule.setPeriods(periods);
        return schedule;
    }
}
