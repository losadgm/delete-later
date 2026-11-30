package ips103.app.service.employee.impl.command;

import ips103.app.domain.entity.Employee;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.auth.session.Session;
import ips103.app.service.exceptions.AccessDeniedException;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that returns the employee of the signed-in user.
 */
@RequiresPermission(Permission.VIEW_OWN_EMPLOYEE)
public class FindCurrentEmployee implements Command<Employee> {
    private final Session session;

    /**
     * Creates the command.
     *
     * @param session session whose employee is read.
     */
    public FindCurrentEmployee(Session session) {
        assert session != null : "the session cannot be null";
        this.session = session;
    }

    /**
     * Reads the employee of the session and checks that it is still active.
     *
     * @param work operations available during the command.
     * @return the employee.
     * @throws BusinessException if the session holds no employee, or the employee
     *                           does not exist or is inactive.
     */
    @Override
    public Employee execute(UnitOfWork work) throws BusinessException {
        long employeeId = session.employeeId()
                .orElseThrow(() -> new AccessDeniedException(AccessDeniedException.Reason.NO_SESSION,
                        "The session holds no employee"));
        Employee employee = BusinessChecks.requirePresent(work.forEmployees().findById(employeeId),
                "employeeId", "employee.missing");
        BusinessChecks.check(employee.isActive(), "employeeId", "employee.inactive");
        return employee;
    }
}
