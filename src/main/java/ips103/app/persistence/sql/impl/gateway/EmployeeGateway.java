package ips103.app.persistence.sql.impl.gateway;

import java.sql.Connection;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

import lombok.SneakyThrows;
import org.apache.commons.dbutils.QueryRunner;
import org.apache.commons.dbutils.handlers.BeanListHandler;
import org.apache.commons.dbutils.handlers.ScalarHandler;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.value.EmployeeCriteria;
import ips103.app.domain.value.WorkdayType;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.utils.SqlQueries;

/**
 * Table Data Gateway of the {@code Employees} table.
 *
 * <p>
 * Persists and retrieves employees of the {@link Employee} domain. An employee is
 * read with the personal data of its person, but this gateway only writes the
 * employment: {@link PersonGateway} writes the personal data.
 */
public class EmployeeGateway {
    /** Initial version assigned by the database on insert. */
    private static final int INITIAL_VERSION = 1;

    /** An inserted employee is active; de-registration is a logical delete. */
    private static final boolean INITIAL_ACTIVE = true;

    private static final String SQL_INSERT = SqlQueries.get("employee.insert");
    private static final String SQL_FIND_BY_ID = SqlQueries.get("employee.findById");
    private static final String SQL_FIND_BY_NIF = SqlQueries.get("employee.findByNif");
    private static final String SQL_FIND_BY_EMAIL = SqlQueries.get("employee.findByEmail");
    private static final String SQL_FIND_BY_PERSON_ID = SqlQueries.get("employee.findByPersonId");
    private static final String SQL_FIND_ACTIVE = SqlQueries.get("employee.findActive");
    private static final String SQL_FIND_ACTIVE_BY_WORK_TEAM = SqlQueries.get("employee.findActiveByWorkTeam");
    private static final String SQL_UPDATE = SqlQueries.get("employee.update");
    private static final String SQL_DEACTIVATE = SqlQueries.get("employee.deactivate");
    private static final String SQL_FIND_PAGE = SqlQueries.get("employee.findPage");
    private static final String SQL_COUNT = SqlQueries.get("employee.count");

    private static final String SQL_FIND_ALL_ACTIVE = SqlQueries.get("employee.findAllActive");
    private static final String SQL_FIND_ON_DUTY_FOR_FACILITY = SqlQueries.get("employee.findOnDutyForFacility");
    /** The work periods store their times as text in this format. */
    private static final DateTimeFormatter HOUR_MINUTE = DateTimeFormatter.ofPattern("HH:mm");

    private final QueryRunner runner = new QueryRunner();

    /**
     * Inserts an employee and returns the id assigned by the database.
     *
     * @param connection open transaction connection.
     * @param employee   employee to insert; the generated id and version are
     *                   assigned to it.
     * @return the generated id.
     * @throws PersistenceException if the insert fails or the database does not
     *                              generate an id.
     */
    @SneakyThrows
    public long insert(Connection connection, Employee employee) {
        check(employee);

        // The JDBC driver decides the numeric type of the generated id, so read it as
        // Number.
        assert employee.getPersonId() > 0 : "the person must be saved first: " + employee.getPersonId();
        Number id = runner.insert(connection, SQL_INSERT, new ScalarHandler<Number>(), employee.getPersonId(),
                employee.getScheduleId(), employee.getWorkTeamId());
        if (id == null)
            throw new PersistenceException("The database did not generate an id for the employee");
        employee.setId(id.longValue());
        employee.setVersion(INITIAL_VERSION);
        employee.setActive(INITIAL_ACTIVE);
        return id.longValue();
    }

    /**
     * Finds an employee by id.
     *
     * @param connection open transaction connection.
     * @param id         employee id.
     * @return the employee found, or {@code Optional.empty()} if it does not exist.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public Optional<Employee> findById(Connection connection, long id) {
        assert id > 0 : "employee id must be positive: " + id;

        return runner.query(connection, SQL_FIND_BY_ID,
                new BeanListHandler<>(Employee.class), id).stream().findFirst();
    }

    /**
     * Finds an employee by nif.
     *
     * @param connection open transaction connection.
     * @param nif        identity document of the employee.
     * @return the employee found, or {@code Optional.empty()} if it does not exist.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public Optional<Employee> findByNif(Connection connection, String nif) {
        assert nif != null && !nif.isBlank() : "nif cannot be blank";

        return runner.query(connection, SQL_FIND_BY_NIF,
                new BeanListHandler<>(Employee.class), nif).stream().findFirst();
    }

    /**
     * Finds an employee by email.
     *
     * @param connection open transaction connection.
     * @param email      email of the employee.
     * @return the employee found, or {@code Optional.empty()} if it does not exist.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public Optional<Employee> findByEmail(Connection connection, String email) {
        assert email != null && !email.isBlank() : "email cannot be blank";

        return runner.query(connection, SQL_FIND_BY_EMAIL,
                new BeanListHandler<>(Employee.class), email).stream().findFirst();
    }

    /**
     * Finds the employment of a person.
     *
     * @param connection open transaction connection.
     * @param personId   id of the person.
     * @return the employee found, or {@code Optional.empty()} if the person is
     *         not an employee.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public Optional<Employee> findByPersonId(Connection connection, long personId) {
        assert personId > 0 : "person id must be positive: " + personId;

        return runner.query(connection, SQL_FIND_BY_PERSON_ID,
                new BeanListHandler<>(Employee.class), personId).stream().findFirst();
    }

    /**
     * Returns the active employees, ordered by surname and name.
     *
     * @param connection open transaction connection.
     * @return active employees.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<Employee> findActive(Connection connection) {
        return runner.query(connection, SQL_FIND_ACTIVE, new BeanListHandler<>(Employee.class));
    }

    /**
     * Returns the active employees of a work team, ordered by id.
     *
     * @param connection open transaction connection.
     * @param workTeamId id of the work team.
     * @return the active employees of the team; empty if it has none.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<Employee> findActiveByWorkTeam(Connection connection, long workTeamId) {
        assert workTeamId > 0 : "work team id must be positive: " + workTeamId;

        return runner.query(connection, SQL_FIND_ACTIVE_BY_WORK_TEAM,
                new BeanListHandler<>(Employee.class), workTeamId);
    }

    /**
     * Returns a page of employees that match the criteria, ordered by the sort of
     * the criteria (or by id).
     *
     * @param connection open transaction connection.
     * @param criteria   search, filter and sort of the employees.
     * @param offset     number of employees to skip.
     * @param limit      maximum number of employees to return.
     * @return the employees of the page; empty if there are none after the
     *         offset.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<Employee> findPage(Connection connection, EmployeeCriteria criteria, int offset, int limit) {
        assert criteria != null : "criteria cannot be null";
        assert offset >= 0 : "the offset cannot be negative: " + offset;
        assert limit > 0 : "the page size must be positive: " + limit;

        String text = criteria.getText().trim();
        String pattern = "%" + text + "%";
        String workdayType = criteria.getWorkdayType().map(WorkdayType::name).orElse("");
        int active = activeValue(criteria);
        String sql = SQL_FIND_PAGE.replace("{orderBy}", orderBy(criteria));
        return runner.query(connection, sql, new BeanListHandler<>(Employee.class), text, pattern,
                pattern, pattern, pattern, workdayType, workdayType, active, active, limit, offset);
    }

    /** Builds the ORDER BY clause of the page query from the criteria. */
    private String orderBy(EmployeeCriteria criteria) {
        String column = switch (criteria.getSort()) {
            case NAME -> "pe.name";
            case SURNAME -> "pe.surname";
            case NIF -> "pe.nif";
            case EMAIL -> "pe.email";
        };
        return column + (criteria.isAscending() ? " ASC" : " DESC") + ", e.id";
    }

    /** Maps the status filter to the sentinel used in the WHERE clause. */
    private int activeValue(EmployeeCriteria criteria) {
        return switch (criteria.getStatus()) {
            case ACTIVE -> 1;
            case INACTIVE -> 0;
            case ANY -> -1;
        };
    }

    /**
     * Counts the employees that match the criteria.
     *
     * @param connection open transaction connection.
     * @param criteria   search and filter of the employees.
     * @return the number of employees that match the criteria.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public long count(Connection connection, EmployeeCriteria criteria) {
        assert criteria != null : "criteria cannot be null";

        String text = criteria.getText().trim();
        String pattern = "%" + text + "%";
        String workdayType = criteria.getWorkdayType().map(WorkdayType::name).orElse("");
        int active = activeValue(criteria);
        return runner.query(connection, SQL_COUNT, new ScalarHandler<Number>(), text, pattern, pattern, pattern,
                pattern, workdayType, workdayType, active, active).longValue();
    }

    /**
     * Updates an employee; fails if it changed since it was read, so that change is
     * not lost.
     *
     * @param connection open transaction connection.
     * @param employee   employee with the data to save (identified by id and
     *                   version).
     * @return the number of affected rows (1 if it was updated).
     * @throws PersistenceException if the row changed since it was read, or the
     *                              update fails.
     */
    @SneakyThrows
    public int update(Connection connection, Employee employee) {
        check(employee);
        assert employee.getId() > 0 : "employee id must be positive: " + employee.getId();

        int rows = runner.update(connection, SQL_UPDATE, employee.getScheduleId(), employee.getWorkTeamId(),
                employee.isActive(), employee.getId(), employee.getVersion());
        if (rows == 0)
            throw new PersistenceException("Employee " + employee.getId()
                    + " changed since it was read; update cancelled");
        employee.setVersion(employee.getVersion() + 1);
        return rows;
    }

    /**
     * De-registers an employee (logical delete); fails if it changed since it was
     * read, so that change is not lost.
     *
     * @param connection open transaction connection.
     * @param employee   employee to de-register (identified by id and version); the
     *                   new state and version are assigned to it.
     * @return the number of affected rows (1 if it was de-registered).
     * @throws PersistenceException if the row changed since it was read, or the
     *                              update fails.
     */
    @SneakyThrows
    public int deactivate(Connection connection, Employee employee) {
        assert employee != null : "employee cannot be null";
        assert employee.getId() > 0 : "employee id must be positive: " + employee.getId();

        int rows = runner.update(connection, SQL_DEACTIVATE, employee.getId(), employee.getVersion());
        if (rows == 0)
            throw new PersistenceException("Employee " + employee.getId()
                    + " changed since it was read; de-registration cancelled");
        employee.setActive(false);
        employee.setVersion(employee.getVersion() + 1);
        return rows;
    }

    /**
     * Checks the preconditions of the employee to insert, update or de-register.
     */
    private static void check(Employee employee) {
        assert employee != null : "employee cannot be null";
        assert !employee.getNif().isBlank() : "nif cannot be blank";
        assert !employee.getName().isBlank() : "name cannot be blank";
        assert !employee.getSurname().isBlank() : "surname cannot be blank";
        assert !employee.getEmail().isBlank() : "email cannot be blank";
        assert !employee.getAddressLine1().isBlank()
                : "the first line of the address cannot be blank";
        assert employee.getAddressLine2() != null
                : "the second line of the address cannot be null, empty text if unused";
        assert employee.getScheduleId() > 0 : "scheduleId must be positive: " + employee.getScheduleId();
    }

    /**
     * Finds all the active employees, ordered by surname and name.
     *
     * @param connection open transaction connection.
     * @return the active employees, empty if there are none.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<Employee> findAllActive(Connection connection) {
        return runner.query(connection, SQL_FIND_ALL_ACTIVE, new BeanListHandler<>(Employee.class));
    }

    /**
     * Finds the active employees of the team of a facility who are scheduled to
     * work within the 72 hours that follow the given moment.
     *
     * @param connection open transaction connection.
     * @param facilityId facility whose team is checked.
     * @param when       moment the 72 hours start from.
     * @return the employees scheduled to work, ordered by id.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<Employee> findOnDutyForFacility(Connection connection, long facilityId, LocalDateTime when) {
        assert facilityId > 0 : "facility id must be positive: " + facilityId;
        assert when != null : "the moment cannot be null";

        String time = when.toLocalTime().format(HOUR_MINUTE);
        String today = when.getDayOfWeek().name();
        String tomorrow = when.plusDays(1).getDayOfWeek().name();
        String afterTomorrow = when.plusDays(2).getDayOfWeek().name();
        String lastDay = when.plusDays(3).getDayOfWeek().name();
        return runner.query(connection, SQL_FIND_ON_DUTY_FOR_FACILITY, new BeanListHandler<>(Employee.class),
                facilityId, today, time, tomorrow, afterTomorrow, lastDay, time);
    }
}
