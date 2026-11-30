package ips103.app.service.employee;

import java.util.List;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.value.EmployeeCriteria;
import ips103.app.domain.value.Page;
import ips103.app.service.exceptions.BusinessException;

/**
 * Service to create, edit and de-register employees, and to read them with
 * their weekly schedule.
 *
 * <p>
 * Any operation can also fail with {@link ips103.app.service.exceptions.UnexpectedException} if the data
 * layer fails.
 */
public interface EmployeeService {

    /**
     * Creates an employee with the given weekly schedule.
     *
     * @param employeeData employee to create (its id and version are assigned when
     *                     saved).
     * @param scheduleData weekly schedule of the employee, with its work periods.
     * @return the created employee.
     * @throws BusinessException if the employee or the schedule break a business
     *                           rule.
     */
    Employee createEmployee(Employee employeeData, Schedule scheduleData) throws BusinessException;

    /**
     * Updates the employee identified by its id and its weekly schedule.
     *
     * @param employeeData employee with the new data; its id identifies the record
     *                     to update.
     * @param scheduleData new weekly schedule of the employee, with its work
     *                     periods.
     * @return the updated employee.
     * @throws BusinessException if the employee does not exist or the new data
     *                           breaks a business rule.
     */
    Employee editEmployee(Employee employeeData, Schedule scheduleData) throws BusinessException;

    /**
     * De-registers the employee with the given id (logical delete).
     *
     * @param employeeId id of the employee to de-register.
     * @return the de-registered employee.
     * @throws BusinessException if the employee does not exist or is already
     *                           de-registered.
     */
    Employee deleteEmployee(long employeeId) throws BusinessException;

    /**
     * Returns the data of an employee.
     *
     * @param employeeId id of the employee to read.
     * @return the employee with the given id.
     * @throws BusinessException if there is no employee with that id.
     */
    Employee employee(long employeeId) throws BusinessException;

    /**
     * Returns the employee linked to the signed-in user.
     *
     * @return the employee of the session.
     * @throws BusinessException if there is no signed-in employee or it is
     *                           inactive.
     */
    Employee currentEmployee() throws BusinessException;

    /**
     * Returns a page of employees that match the criteria, ordered by id.
     *
     * @param criteria search and filter of the employees.
     * @param page     page number, starting at 0.
     * @param size     employees per page.
     * @return the requested page, with its position and the total of employees
     *         that match the criteria.
     */
    Page<Employee> pageOfEmployees(EmployeeCriteria criteria, int page, int size) throws BusinessException;

    /**
     * Returns the weekly schedule of an employee, with its work periods.
     *
     * @param employeeId id of the employee whose schedule is read.
     * @return the weekly schedule of the employee.
     * @throws BusinessException if the employee or its schedule do not exist.
     */
    Schedule scheduleOfEmployee(long employeeId) throws BusinessException;

    /**
     * Lists all the active employees, ordered by surname and name, with all their
     * data, for those who manage the staff.
     *
     * @return the active employees, empty if there are none.
     * @throws BusinessException if the list cannot be read or the session may not.
     */
    List<Employee> listActiveEmployees() throws BusinessException;

    /**
     * Lists all the active employees by name only, ordered by surname and name, as
     * any member of the staff may see them.
     *
     * @return the active employees, empty if there are none.
     * @throws BusinessException if the list cannot be read or the session may not.
     */
    List<Colleague> listColleagues() throws BusinessException;

    /**
     * An employee as a colleague sees them: nothing of their personal data but the
     * name.
     *
     * @param id      id of the employee.
     * @param name    their name.
     * @param surname their surname.
     */
    record Colleague(long id, String name, String surname) {

        /** Checks that the name is given. */
        public Colleague {
            assert name != null && surname != null : "the name and the surname cannot be null";
        }

        /** @return the name and the surname. */
        public String fullName() {
            return (name + " " + surname).trim();
        }
    }
}
