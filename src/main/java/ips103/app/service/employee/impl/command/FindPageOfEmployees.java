package ips103.app.service.employee.impl.command;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.value.EmployeeCriteria;
import ips103.app.domain.value.Page;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;

/**
 * Command that reads a page of the employees that match a criteria.
 */
@RequiresPermission(Permission.VIEW_EMPLOYEES)
public class FindPageOfEmployees implements Command<Page<Employee>> {
    private final EmployeeCriteria criteria;
    private final int page;
    private final int size;

    /**
     * Creates the command.
     *
     * @param criteria filter and order of the employees.
     * @param page     number of the page, from zero.
     * @param size     number of employees per page.
     */
    public FindPageOfEmployees(EmployeeCriteria criteria, int page, int size) {
        assert criteria != null : "the criteria cannot be null";

        this.criteria = criteria;
        this.page = page;
        this.size = size;
    }

    /**
     * Reads the page of employees.
     *
     * @param work operations available during the command.
     * @return the page of employees.
     */
    @Override
    public Page<Employee> execute(UnitOfWork work) {
        return work.forEmployees().findPage(criteria, page, size);
    }
}
