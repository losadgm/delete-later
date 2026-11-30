package ips103.app.service.employee.impl.command;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Schedule;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that reads the weekly schedule of an employee.
 */
@RequiresPermission(Permission.VIEW_EMPLOYEES)
public class FindEmployeeSchedule implements Command<Schedule> {

    private final long employeeId;

    /**
     * Creates the command.
     * 
     * @param employeeId id of the employee whose schedule is read.
     */
    public FindEmployeeSchedule(long employeeId) {
        assert employeeId > 0 : "employee id must be positive: " + employeeId;

        this.employeeId = employeeId;
    }

    /**
     * Reads the weekly schedule of the employee.
     * 
     * @param work operations available during the command.
     * @return the weekly schedule of the employee.
     * @throws BusinessException if the employee or its schedule do not exist.
     */
    @Override
    public Schedule execute(UnitOfWork work) throws BusinessException {
        Employee employee = BusinessChecks.requirePresent(work.forEmployees().findById(employeeId),
                "Employee " + employeeId + " does not exist");
        return BusinessChecks.requirePresent(work.forSchedules().findById(employee.getScheduleId()),
                "Schedule " + employee.getScheduleId() + " does not exist");
    }

}
