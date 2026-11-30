package ips103.app.persistence;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.value.EmployeeCriteria;
import ips103.app.domain.value.Page;

/**
 * Access to the employees.
 */
public interface Employees {

    /**
     * Saves a new employee, with the person whose personal data it carries. The
     * person is identified by the nif: a person who already exists, for instance a
     * member, is employed with the given personal data, and anyone else is saved
     * as a new person.
     *
     * @param employee employee to save; the assigned ids and versions of the
     *                 employee and of its person are set on it.
     * @return the saved employee.
     */
    Employee save(Employee employee);

    /**
     * Returns the employee with the given id.
     *
     * @param id employee id.
     * @return the employee, or {@code Optional.empty()} if there is none with that
     *         id.
     */
    Optional<Employee> findById(long id);

    /**
     * Returns the employee with the given nif.
     *
     * @param nif identity document of the employee.
     * @return the employee, or {@code Optional.empty()} if there is none with that
     *         nif.
     */
    Optional<Employee> findByNif(String nif);

    /**
     * Returns the employee with the given email.
     *
     * @param email email of the employee.
     * @return the employee, or {@code Optional.empty()} if there is none with that
     *         email.
     */
    Optional<Employee> findByEmail(String email);

    /**
     * Returns the employment of a person.
     *
     * @param personId id of the person.
     * @return the employee, or {@code Optional.empty()} if the person is not an
     *         employee.
     */
    Optional<Employee> findByPersonId(long personId);

    /**
     * Returns the active employees, ordered by surname and name.
     *
     * @return active employees.
     */
    List<Employee> findActive();

    /**
     * Returns the active employees of a work team, ordered by id.
     *
     * @param workTeamId id of the work team.
     * @return the active employees of the team, empty if it has none.
     */
    List<Employee> findActiveByWorkTeam(long workTeamId);

    /**
     * Returns a page of employees that match the criteria, ordered by id.
     *
     * @param criteria search and filter of the employees.
     * @param page     page number, starting at 0.
     * @param size     employees per page.
     * @return the requested page, with its position and the total of employees
     *         that match the criteria.
     */
    Page<Employee> findPage(EmployeeCriteria criteria, int page, int size);

    /**
     * Updates an existing employee and its personal data, failing if either changed
     * since it was read.
     *
     * @param employee employee with the data to save (identified by id and
     *                 version, and its person by personId and personVersion).
     * @return the updated employee.
     */
    Employee update(Employee employee);

    /**
     * De-registers an employee (logical delete).
     *
     * @param employee employee to de-register (identified by id and version).
     */
    void deactivate(Employee employee);

    /**
     * Returns all the active employees, ordered by surname and name.
     *
     * @return the active employees, empty if there are none.
     */
    List<Employee> findAllActive();

    /**
     * Returns the active employees of the team that looks after a facility who
     * are scheduled to work within the 72 hours that follow the given moment.
     *
     * @param facilityId facility whose team is checked.
     * @param when       moment the 72 hours start from.
     * @return the employees scheduled to work, ordered by id; empty if nobody is.
     */
    List<Employee> findOnDutyForFacility(long facilityId, LocalDateTime when);
}
