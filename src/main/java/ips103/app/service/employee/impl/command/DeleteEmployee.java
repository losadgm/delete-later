package ips103.app.service.employee.impl.command;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.validation.ValidationResult;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that de-registers an employee (logical delete).
 */
@RequiresPermission(Permission.DELETE_EMPLOYEE)
public class DeleteEmployee implements Command<Employee> {
    private final long id;

    /**
     * Creates the command.
     *
     * @param id id of the employee to de-register.
     */
    public DeleteEmployee(long id) {
        assert id > 0 : "employee id must be positive: " + id;
        this.id = id;
    }

    /**
     * Checks that the employee exists and is not de-registered yet, and
     * de-registers it.
     *
     * @param work operations available during the command.
     * @return the de-registered employee.
     * @throws BusinessException if the employee does not exist or is already
     *                           de-registered.
     */
    @Override
    public Employee execute(UnitOfWork work) throws BusinessException {
        Employee employee = BusinessChecks.requirePresent(work.forEmployees().findById(id),
                "Employee " + id + " does not exist");

        ValidationResult validation = employee.validateDeactivation();
        BusinessChecks.check(validation);

        work.forEmployees().deactivate(employee);
        return employee;
    }
}
