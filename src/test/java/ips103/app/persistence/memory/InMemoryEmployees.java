package ips103.app.persistence.memory;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Person;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.value.EmployeeCriteria;
import ips103.app.domain.value.Page;
import ips103.app.persistence.Employees;
import ips103.app.service.exceptions.UnexpectedException;

/**
 * In-memory implementation of the {@link Employees} port, for running
 * the application without a database.
 */
public final class InMemoryEmployees implements Employees {
    private static final int INITIAL_VERSION = 1;

    private final InMemorySchedules schedules;
    private final InMemoryPeople people;
    /** The employment of each employee: its personal data are read from its person. */
    private final Map<Long, Employee> byId = new LinkedHashMap<>();
    private long nextId = 1;

    /**
     * Creates the repository resolving the workday type from the schedules and
     * the personal data from the people.
     *
     * @param schedules repository of the schedules.
     * @param people    store of the people.
     */
    InMemoryEmployees(InMemorySchedules schedules, InMemoryPeople people) {
        this.schedules = schedules;
        this.people = people;
    }

    /** {@inheritDoc} */
    @Override
    public Employee save(Employee employee) {
        Person person = employee.person();
        people.save(person);
        employee.setPersonId(person.getId());
        employee.setPersonVersion(person.getVersion());
        employee.setId(nextId++);
        employee.setVersion(INITIAL_VERSION);
        employee.setActive(true);
        byId.put(employee.getId(), copyOf(employee));
        return employee;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Employee> findById(long id) {
        return Optional.ofNullable(byId.get(id)).map(this::read);
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Employee> findByNif(String nif) {
        return all().filter(employee -> employee.getNif().equals(nif)).findFirst();
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Employee> findByEmail(String email) {
        return all().filter(employee -> employee.getEmail().equals(email)).findFirst();
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Employee> findByPersonId(long personId) {
        return all().filter(employee -> employee.getPersonId() == personId).findFirst();
    }

    /** {@inheritDoc} */
    @Override
    public List<Employee> findActive() {
        return all().filter(Employee::isActive).toList();
    }

    /** {@inheritDoc} */
    @Override
    public List<Employee> findActiveByWorkTeam(long workTeamId) {
        return all().filter(Employee::isActive)
                .filter(employee -> employee.getWorkTeamId() != null
                        && employee.getWorkTeamId() == workTeamId).toList();
    }

    /** {@inheritDoc} */
    @Override
    public Page<Employee> findPage(EmployeeCriteria criteria, int page, int size) {
        assert page >= 0 : "page must be zero or positive: " + page;
        assert size > 0 : "page size must be positive: " + size;

        List<Employee> filtered = all()
                .filter(employee -> matches(employee, criteria))
                .sorted(comparator(criteria))
                .toList();
        int from = Math.min(page * size, filtered.size());
        int to = Math.min(from + size, filtered.size());
        return new Page<>(new ArrayList<>(filtered.subList(from, to)), page, size, filtered.size());
    }

    private static Comparator<Employee> comparator(EmployeeCriteria criteria) {
        Comparator<Employee> byColumn = switch (criteria.getSort()) {
            case NAME -> Comparator.comparing(Employee::getName);
            case SURNAME -> Comparator.comparing(Employee::getSurname);
            case NIF -> Comparator.comparing(Employee::getNif);
            case EMAIL -> Comparator.comparing(Employee::getEmail);
        };
        if (!criteria.isAscending())
            byColumn = byColumn.reversed();
        return byColumn.thenComparingLong(Employee::getId);
    }

    private boolean matches(Employee employee, EmployeeCriteria criteria) {
        String text = criteria.getText().trim().toLowerCase(Locale.ROOT);
        boolean matchesText = text.isEmpty()
                || containsIgnoreCase(employee.getNif(), text)
                || containsIgnoreCase(employee.getName(), text)
                || containsIgnoreCase(employee.getSurname(), text)
                || containsIgnoreCase(employee.getEmail(), text);
        boolean matchesType = criteria.getWorkdayType()
                .map(wanted -> schedules.findById(employee.getScheduleId())
                        .map(Schedule::getWorkdayType)
                        .filter(wanted::equals)
                        .isPresent())
                .orElse(true);
        boolean matchesStatus = switch (criteria.getStatus()) {
            case ACTIVE -> employee.isActive();
            case INACTIVE -> !employee.isActive();
            case ANY -> true;
        };
        return matchesText && matchesType && matchesStatus;
    }

    private static boolean containsIgnoreCase(String value, String text) {
        return value.toLowerCase(Locale.ROOT).contains(text);
    }

    /** {@inheritDoc} */
    @Override
    public void deactivate(Employee employee) {
        Employee stored = byId.get(employee.getId());
        if (stored == null || stored.getVersion() != employee.getVersion())
            throw new UnexpectedException("Employee " + employee.getId() + " changed since it was read");
        employee.setActive(false);
        employee.setVersion(stored.getVersion() + 1);
        byId.put(employee.getId(), copyOf(employee));
    }

    /** {@inheritDoc} */
    @Override
    public Employee update(Employee employee) {
        Employee stored = byId.get(employee.getId());
        if (stored == null || stored.getVersion() != employee.getVersion())
            throw new UnexpectedException("Employee " + employee.getId() + " changed since it was read");
        Person person = employee.person();
        people.update(person);
        employee.setPersonVersion(person.getVersion());
        employee.setVersion(stored.getVersion() + 1);
        byId.put(employee.getId(), copyOf(employee));
        return employee;
    }

    /** Number of stored employees. */
    public int count() {
        return byId.size();
    }

    Map<Long, Employee> snapshot() {
        return new LinkedHashMap<>(byId);
    }

    void restore(Map<Long, Employee> state) {
        byId.clear();
        byId.putAll(state);
    }

    /** Every employee, with the current personal data of its person. */
    private Stream<Employee> all() {
        return byId.values().stream().map(this::read);
    }

    /** A copy of a stored employee, with the current personal data of its person. */
    private Employee read(Employee stored) {
        Employee employee = copyOf(stored);
        Person person = people.get(stored.getPersonId());
        employee.setPersonVersion(person.getVersion());
        employee.setNif(person.getNif());
        employee.setName(person.getName());
        employee.setSurname(person.getSurname());
        employee.setEmail(person.getEmail());
        employee.setAddressLine1(person.getAddressLine1());
        employee.setAddressLine2(person.getAddressLine2());
        return employee;
    }

    private static Employee copyOf(Employee employee) {
        return new Employee(employee.getId(), employee.getVersion(), employee.getNif(), employee.getName(),
                employee.getSurname(), employee.getEmail(), employee.getAddressLine1(),
                employee.getAddressLine2(), employee.getScheduleId(), employee.getWorkTeamId(),
                employee.isActive(), employee.getPersonId(),
                employee.getPersonVersion());
    }

    /** {@inheritDoc} */
    @Override
    public List<Employee> findAllActive() {
        return all().filter(Employee::isActive)
                .sorted(Comparator.comparing(Employee::getSurname).thenComparing(Employee::getName)
                        .thenComparing(Employee::getId)).toList();
    }

    /**
     * {@inheritDoc} Nobody is on duty in memory: there are no teams or schedules
     * here.
     */
    @Override
    public List<Employee> findOnDutyForFacility(long facilityId, LocalDateTime when) {
        return List.of();
    }
}
