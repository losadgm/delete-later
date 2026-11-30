package ips103.app.service.employee.impl.command;

import ips103.app.domain.entity.Employee;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that reads an employee.
 */
@RequiresPermission(Permission.VIEW_EMPLOYEES)
public class FindEmployee implements Command<Employee> {
    private final long employeeId;

    /**
     * Creates the command.
     *
     * @param employeeId id of the employee to read.
     */
    public FindEmployee(long employeeId) {
        this.employeeId = employeeId;
    }

    /**
     * Reads the employee.
     *
     * @param work operations available during the command.
     * @return the employee.
     * @throws BusinessException if the employee does not exist.
     */
    @Override
    public Employee execute(UnitOfWork work) throws BusinessException {
        return BusinessChecks.requirePresent(work.forEmployees().findById(employeeId),
                "Employee " + employeeId + " does not exist");
    }
}
