package ips103.app.service.employee.impl.command;

import java.util.ArrayList;
import java.util.List;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.validation.ValidationResult;
import ips103.app.domain.validation.WeeklySchedulePolicy;
import ips103.app.domain.validation.WorkTeamCoveragePolicy;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that updates an employee and its weekly schedule.
 */
@RequiresPermission(Permission.EDIT_EMPLOYEE)
public class EditEmployee implements Command<Employee> {
    private final Employee employeeData;
    private final Schedule scheduleData;

    /**
     * Creates the command.
     *
     * @param employeeData new data of the employee; its id identifies the record to
     *                     update.
     * @param scheduleData new weekly schedule data of the employee, with its work
     *                     periods.
     */
    public EditEmployee(Employee employeeData, Schedule scheduleData) {
        assert employeeData != null : "data cannot be null";
        assert employeeData.getId() > 0 : "employee id must be positive: " + employeeData.getId();
        assert scheduleData != null : "schedule cannot be null";

        this.employeeData = employeeData;
        this.scheduleData = scheduleData;
    }

    /**
     * Applies the new data to the employee and its schedule, and stores both; a
     * de-registered employee is reactivated.
     *
     * @param work operations available during the command.
     * @return the employee with the new data and its new version.
     * @throws BusinessException if the employee does not exist, the new nif is
     *                           already used by another employee, or the new data
     *                           breaks a business rule.
     */
    @Override
    public Employee execute(UnitOfWork work) throws BusinessException {
        Employee existingEmployee = BusinessChecks.requirePresent(work.forEmployees().findById(employeeData.getId()),
                "Employee " + employeeData.getId() + " does not exist");

        Schedule existingSchedule = BusinessChecks.requirePresent(
                work.forSchedules().findById(existingEmployee.getScheduleId()),
                "Schedule " + existingEmployee.getScheduleId() + " does not exist");

        existingEmployee.copyPersonalDataFrom(employeeData);
        existingEmployee.setActive(true);
        existingSchedule.copyDataFrom(scheduleData);

        ValidationResult validation = existingEmployee.validate();
        validation.addAll(WeeklySchedulePolicy.validate(existingSchedule));
        // The employee that holds the nif or email cannot be the one being edited.
        boolean nifTakenByAnother = work.forEmployees().findByNif(existingEmployee.getNif())
                .filter(other -> other.getId() != existingEmployee.getId()).isPresent();
        boolean emailTakenByAnother = work.forEmployees().findByEmail(existingEmployee.getEmail())
                .filter(other -> other.getId() != existingEmployee.getId()).isPresent();
        if (nifTakenByAnother)
            validation.add("nif", "employee.nif.duplicated");
        if (emailTakenByAnother)
            validation.add("email", "employee.email.duplicated");
        if (existingEmployee.getWorkTeamId() != null)
            validation.addAll(validateTeamCoverage(work, existingEmployee, existingSchedule));
        BusinessChecks.check(validation);

        work.forEmployees().update(existingEmployee);
        work.forSchedules().update(existingSchedule);

        return existingEmployee;
    }

    /**
     * Validates that the team of the employee still covers the week with the new
     * schedule.
     *
     * @param work     operations available during the command.
     * @param employee employee being edited.
     * @param schedule new schedule of the employee.
     * @return the broken rules, empty if the team still covers the week.
     */
    private static ValidationResult validateTeamCoverage(UnitOfWork work, Employee employee,
            Schedule schedule) {
        List<Schedule> schedules = new ArrayList<>();
        schedules.add(schedule);
        for (Employee teammate : work.forEmployees().findActiveByWorkTeam(employee.getWorkTeamId())) {
            if (teammate.getId() == employee.getId())
                continue;
            work.forSchedules().findById(teammate.getScheduleId()).ifPresent(schedules::add);
        }
        return WorkTeamCoveragePolicy.validate(schedules);
    }
}
