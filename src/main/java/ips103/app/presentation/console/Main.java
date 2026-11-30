package ips103.app.presentation.console;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.entity.WorkPeriod;
import ips103.app.domain.value.WorkdayType;
import ips103.app.service.employee.EmployeeService;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.exceptions.UnexpectedException;

/**
 * Console entry point: creates a sample employee.
 */
public class Main {

    /**
     * Creates an employee with a full-time schedule.
     *
     * @param args command-line arguments (not used).
     */
    public static void main(String[] args) {
        try {
            CompositionRoot root = new CompositionRoot();
            root.createDatabase();
            root.loadData();
            root.loadDemo();

            EmployeeService employees = root.employees;
            Employee created = employees.createEmployee(employee(), fullTimeSchedule());
            System.out.println("Employee created with id " + created.getId());
        } catch (BusinessException e) {
            System.out.println("Business error: " + e.getMessage());
        } catch (UnexpectedException e) {
            // Failure barrier: a technical error is fatal, we abort.
            System.err.println("Fatal error: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }

    private static Employee employee() {
        Employee employee = new Employee();
        employee.setNif("12345678Z");
        employee.setName("Ada");
        employee.setSurname("Lovelace");
        employee.setEmail("ada@example.com");
        employee.setAddressLine1("Baker Street 221B");
        employee.setAddressLine2("Flat 2");
        return employee;
    }

    private static Schedule fullTimeSchedule() {
        Schedule schedule = new Schedule();
        schedule.setWorkdayType(WorkdayType.FULL_TIME);
        schedule.setPeriods(fullTimePeriods());
        return schedule;
    }

    private static List<WorkPeriod> fullTimePeriods() {
        LocalTime start = LocalTime.of(8, 0);
        LocalTime end = start.plusHours(WorkdayType.FULL_TIME.hoursPerDay());
        List<WorkPeriod> periods = new ArrayList<>();
        for (DayOfWeek day : List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY, DayOfWeek.SATURDAY))
            periods.add(new WorkPeriod(0, 0, 0, day, start, end));
        return periods;
    }
}
