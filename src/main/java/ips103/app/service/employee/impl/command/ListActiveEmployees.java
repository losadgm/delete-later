package ips103.app.service.employee.impl.command;

import java.util.List;

import ips103.app.domain.entity.Employee;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;

/**
 * Command that lists the active employees with all their data, for those who
 * manage the staff.
 */
@RequiresPermission(Permission.VIEW_EMPLOYEES)
public class ListActiveEmployees implements Command<List<Employee>> {

    /**
     * Lists the active employees, ordered by surname and name.
     *
     * @param work operations available during the command.
     * @return the active employees.
     */
    @Override
    public List<Employee> execute(UnitOfWork work) {
        return work.forEmployees().findAllActive();
    }
}
