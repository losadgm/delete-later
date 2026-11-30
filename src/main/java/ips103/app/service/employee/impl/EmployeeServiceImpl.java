package ips103.app.service.employee.impl;

import java.util.List;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.value.EmployeeCriteria;
import ips103.app.domain.value.Page;
import ips103.app.service.CommandExecutor;
import ips103.app.service.auth.session.Session;
import ips103.app.service.employee.EmployeeService;
import ips103.app.service.employee.impl.command.CreateEmployee;
import ips103.app.service.employee.impl.command.DeleteEmployee;
import ips103.app.service.employee.impl.command.EditEmployee;
import ips103.app.service.employee.impl.command.FindCurrentEmployee;
import ips103.app.service.employee.impl.command.FindEmployee;
import ips103.app.service.employee.impl.command.FindEmployeeSchedule;
import ips103.app.service.employee.impl.command.FindPageOfEmployees;
import ips103.app.service.employee.impl.command.ListActiveEmployees;
import ips103.app.service.employee.impl.command.ListColleagues;
import ips103.app.service.exceptions.BusinessException;

/**
 * Service that creates, edits and de-registers employees.
 */
public class EmployeeServiceImpl implements EmployeeService {

    private final CommandExecutor cx;
    private final Session session;

    /**
     * Creates the service.
     *
     * @param cx      executor that runs the commands.
     * @param session session whose employee signs the operations.
     */
    public EmployeeServiceImpl(CommandExecutor cx, Session session) {
        this.cx = cx;
        this.session = session;
    }

    /** {@inheritDoc} */
    @Override
    public Employee createEmployee(Employee employeeData, Schedule scheduleData) throws BusinessException {
        return cx.execute(new CreateEmployee(employeeData, scheduleData));
    }

    /** {@inheritDoc} */
    @Override
    public Employee editEmployee(Employee employeeData, Schedule scheduleData) throws BusinessException {
        return cx.execute(new EditEmployee(employeeData, scheduleData));
    }

    /** {@inheritDoc} */
    @Override
    public Employee deleteEmployee(long id) throws BusinessException {
        return cx.execute(new DeleteEmployee(id));
    }

    /** {@inheritDoc} */
    @Override
    public Employee employee(long id) throws BusinessException {
        return cx.execute(new FindEmployee(id));
    }

    /** {@inheritDoc} */
    @Override
    public Employee currentEmployee() throws BusinessException {
        return cx.execute(new FindCurrentEmployee(session));
    }

    /** {@inheritDoc} */
    @Override
    public Page<Employee> pageOfEmployees(EmployeeCriteria criteria, int page, int size) throws BusinessException {
        return cx.execute(new FindPageOfEmployees(criteria, page, size));
    }

    /** {@inheritDoc} */
    @Override
    public Schedule scheduleOfEmployee(long id) throws BusinessException {
        return cx.execute(new FindEmployeeSchedule(id));
    }

    /** {@inheritDoc} */
    @Override
    public List<Employee> listActiveEmployees() throws BusinessException {
        return cx.execute(new ListActiveEmployees());
    }

    /** {@inheritDoc} */
    @Override
    public List<Colleague> listColleagues() throws BusinessException {
        return cx.execute(new ListColleagues());
    }
}
