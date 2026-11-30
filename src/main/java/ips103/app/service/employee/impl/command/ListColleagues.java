package ips103.app.service.employee.impl.command;

import java.util.List;

import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.employee.EmployeeService.Colleague;

/**
 * Command that lists the active employees by name only, as a colleague sees them.
 */
@RequiresPermission(Permission.LIST_ACTIVE_EMPLOYEES)
public final class ListColleagues implements Command<List<Colleague>> {

    /**
     * Lists the active employees, ordered by surname and name, without the rest of
     * their personal data.
     *
     * @param work operations available during the command.
     * @return the active employees by name.
     */
    @Override
    public List<Colleague> execute(UnitOfWork work) {
        return work.forEmployees().findAllActive().stream()
                .map(employee -> new Colleague(employee.getId(), employee.getName(), employee.getSurname())).toList();
    }
}
