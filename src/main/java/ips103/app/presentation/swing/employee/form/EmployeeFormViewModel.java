package ips103.app.presentation.swing.employee.form;

import java.time.DayOfWeek;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.validation.ValidationError;
import ips103.app.domain.value.WorkdayType;
import ips103.app.presentation.swing.timetable.WeekTimetableModel;

/**
 * State of the create and edit employee window.
 */
public class EmployeeFormViewModel {
    private final WeekTimetableModel timetable = new WeekTimetableModel();
    private long id;
    private int version;
    private long scheduleId;
    private int scheduleVersion;
    private String nif = "";
    private String name = "";
    private String surname = "";
    private String email = "";
    private String addressLine1 = "";
    private String addressLine2 = "";

    /** Creates the state of an employee that does not exist yet. */
    public EmployeeFormViewModel() {
    }

    /**
     * Creates the state of an employee that already exists.
     *
     * @param employee data of the employee.
     * @param schedule weekly schedule of the employee, with its work periods.
     */
    public EmployeeFormViewModel(Employee employee, Schedule schedule) {
        assert employee != null : "employee cannot be null";
        assert schedule != null : "schedule cannot be null";

        this.id = employee.getId();
        this.version = employee.getVersion();
        this.scheduleId = schedule.getId();
        this.scheduleVersion = schedule.getVersion();
        this.nif = employee.getNif();
        this.name = employee.getName();
        this.surname = employee.getSurname();
        this.email = employee.getEmail();
        this.addressLine1 = employee.getAddressLine1();
        this.addressLine2 = employee.getAddressLine2();
        timetable.setWorkdayType(schedule.getWorkdayType());
        timetable.setPeriods(schedule.getPeriods());
    }

    /** @return the timetable of the week. */
    public WeekTimetableModel timetable() {
        return timetable;
    }

    /** @return {@code true} if the window edits an employee that already exists. */
    public boolean isEditing() {
        return id > 0;
    }

    /** @return the chosen workday type, {@code Optional.empty()} if none yet. */
    public Optional<WorkdayType> workdayType() {
        return timetable.workdayType();
    }

    /** @return the nif of the employee. */
    public String nif() {
        return nif;
    }

    /** @return the name of the employee. */
    public String name() {
        return name;
    }

    /** @return the surname of the employee. */
    public String surname() {
        return surname;
    }

    /** @return the email of the employee. */
    public String email() {
        return email;
    }

    /** @return the first line of the address of the employee. */
    public String addressLine1() {
        return addressLine1;
    }

    /** @return the second line of the address, empty if the employee has none. */
    public String addressLine2() {
        return addressLine2;
    }

    /**
     * Sets the nif of the employee.
     *
     * @param nif nif written in the window.
     */
    public void setNif(String nif) {
        this.nif = nif;
    }

    /**
     * Sets the name of the employee.
     *
     * @param name name written in the window.
     */
    public void setName(String name) {
        this.name = name;
    }

    /**
     * Sets the surname of the employee.
     *
     * @param surname surname written in the window.
     */
    public void setSurname(String surname) {
        this.surname = surname;
    }

    /**
     * Sets the email of the employee.
     *
     * @param email email written in the window.
     */
    public void setEmail(String email) {
        this.email = email;
    }

    /**
     * Sets the first line of the address of the employee.
     *
     * @param addressLine1 first line written in the window.
     */
    public void setAddressLine1(String addressLine1) {
        this.addressLine1 = addressLine1;
    }

    /**
     * Sets the second line of the address of the employee.
     *
     * @param addressLine2 second line written in the window; blank means that the
     *                     employee has none.
     */
    public void setAddressLine2(String addressLine2) {
        this.addressLine2 = addressLine2;
    }

    /**
     * Sets the workday type of the employee and fits its work periods.
     *
     * @param workdayType chosen workday type.
     */
    public void setWorkdayType(WorkdayType workdayType) {
        timetable.setWorkdayType(workdayType);
    }

    /**
     * Marks on the timetable the days that the validation found wrong.
     *
     * @param errors broken rules of the employee or its schedule.
     */
    public void markErrors(List<ValidationError> errors) {
        assert errors != null : "the errors cannot be null";

        timetable.clearErrors();
        List<DayOfWeek> days = timetable.daysWithPeriods();
        for (ValidationError error : errors) {
            if (error.property().startsWith("periods"))
                timetable.markWeekError();
            dayOf(error.property(), days).ifPresent(timetable::markError);
        }
    }

    /** @return the employee with the data of the window. */
    public Employee toEmployee() {
        Employee employee = new Employee();
        employee.setId(id);
        employee.setVersion(version);
        employee.setNif(nif);
        employee.setName(name);
        employee.setSurname(surname);
        employee.setEmail(email);
        employee.setAddressLine1(addressLine1);
        employee.setAddressLine2(addressLine2.isBlank() ? "" : addressLine2);
        return employee;
    }

    /** @return the weekly schedule with the work periods of the timetable. */
    public Schedule toSchedule() {
        Schedule schedule = new Schedule();
        schedule.setId(scheduleId);
        schedule.setVersion(scheduleVersion);
        timetable.workdayType().ifPresent(schedule::setWorkdayType);
        schedule.setPeriods(timetable.periods());
        return schedule;
    }

    private static Optional<DayOfWeek> dayOf(String property, List<DayOfWeek> days) {
        int open = property.indexOf('[');
        int close = property.indexOf(']');
        if (open < 0 || close < open + 1)
            return Optional.empty();
        try {
            int index = Integer.parseInt(property.substring(open + 1, close));
            return index >= 0 && index < days.size() ? Optional.of(days.get(index)) : Optional.empty();
        } catch (NumberFormatException error) {
            return Optional.empty();
        }
    }
}
