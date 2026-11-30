package ips103.app.service.employee.impl.command;

import java.util.Optional;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.validation.ValidationResult;
import ips103.app.domain.validation.WeeklySchedulePolicy;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that creates a new employee together with its weekly schedule.
 */
@RequiresPermission(Permission.CREATE_EMPLOYEE)
public class CreateEmployee implements Command<Employee> {
    private final Employee employeeData;
    private final Schedule scheduleData;

    /**
     * Creates the command.
     *
     * @param employeeData employee to create.
     * @param scheduleData weekly schedule of the employee, with its work periods.
     */
    public CreateEmployee(Employee employeeData, Schedule scheduleData) {
        assert employeeData != null : "employee cannot be null";
        assert scheduleData != null : "schedule cannot be null";

        this.employeeData = employeeData;
        this.scheduleData = scheduleData;
    }

    /**
     * Validates the employee and its weekly schedule, and stores both.
     *
     * @param work operations available during the command.
     * @return the employee with the new data and its weekly schedule.
     * @throws BusinessException if the employee or the schedule break a domain
     *                           rule, or if the nif or the email are already used.
     */
    @Override
    public Employee execute(UnitOfWork work) throws BusinessException {
        ValidationResult validation = employeeData.validate();
        validation.addAll(WeeklySchedulePolicy.validate(scheduleData));

        Optional<Employee> sameNif = work.forEmployees().findByNif(employeeData.getNif());
        Optional<Employee> sameEmail = work.forEmployees().findByEmail(employeeData.getEmail());

        // Right now the duplication check is done not regarding the active flag.
        if (sameNif.isPresent())
            validation.add("nif", "employee.nif.duplicated");
        if (sameEmail.isPresent())
            validation.add("email", "employee.email.duplicated");
        BusinessChecks.check(validation);

        long scheduleId = work.forSchedules().save(scheduleData).getId();
        employeeData.setScheduleId(scheduleId);

        work.forEmployees().save(employeeData);

        return employeeData;
    }
}
