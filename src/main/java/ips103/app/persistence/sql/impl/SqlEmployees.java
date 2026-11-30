package ips103.app.persistence.sql.impl;

import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Person;
import ips103.app.domain.value.EmployeeCriteria;
import ips103.app.domain.value.Page;
import ips103.app.persistence.Employees;
import ips103.app.persistence.sql.impl.gateway.EmployeeGateway;
import ips103.app.persistence.sql.impl.gateway.PersonGateway;

/**
 * Implementation of the {@link Employees} contract over the database.
 */
public final class SqlEmployees implements Employees {
    private final Connection connection;
    private final EmployeeGateway employees = new EmployeeGateway();
    private final PersonGateway people = new PersonGateway();

    /**
     * Creates the repository bound to an open connection.
     *
     * @param connection open connection of the transaction in progress.
     */
    public SqlEmployees(Connection connection) {
        assert connection != null : "connection cannot be null";
        this.connection = connection;
    }

    /** {@inheritDoc} */
    @Override
    public Employee save(Employee employee) {
        Person person = employee.person();
        people.save(connection, person);
        employee.setPersonId(person.getId());
        employee.setPersonVersion(person.getVersion());
        employees.insert(connection, employee);
        return employee;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Employee> findById(long id) {
        return employees.findById(connection, id);
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Employee> findByNif(String nif) {
        return employees.findByNif(connection, nif);
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Employee> findByEmail(String email) {
        return employees.findByEmail(connection, email);
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Employee> findByPersonId(long personId) {
        return employees.findByPersonId(connection, personId);
    }

    /** {@inheritDoc} */
    @Override
    public List<Employee> findActive() {
        return employees.findActive(connection);
    }

    /** {@inheritDoc} */
    @Override
    public List<Employee> findActiveByWorkTeam(long workTeamId) {
        return employees.findActiveByWorkTeam(connection, workTeamId);
    }

    /** {@inheritDoc} */
    @Override
    public Page<Employee> findPage(EmployeeCriteria criteria, int page, int size) {
        List<Employee> content = employees.findPage(connection, criteria, page * size, size);
        long total = employees.count(connection, criteria);
        return new Page<>(content, page, size, total);
    }

    /** {@inheritDoc} */
    @Override
    public Employee update(Employee employee) {
        employees.update(connection, employee);
        Person person = employee.person();
        people.update(connection, person);
        employee.setPersonVersion(person.getVersion());
        return employee;
    }

    /** {@inheritDoc} */
    @Override
    public void deactivate(Employee employee) {
        employees.deactivate(connection, employee);
    }

    /** {@inheritDoc} */
    @Override
    public List<Employee> findAllActive() {
        return employees.findAllActive(connection);
    }

    /** {@inheritDoc} */
    @Override
    public List<Employee> findOnDutyForFacility(long facilityId, LocalDateTime when) {
        return employees.findOnDutyForFacility(connection, facilityId, when);
    }
}
