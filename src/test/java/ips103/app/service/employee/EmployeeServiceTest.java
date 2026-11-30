package ips103.app.service.employee;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Member;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.entity.User;
import ips103.app.domain.entity.WorkPeriod;
import ips103.app.domain.value.EmployeeCriteria;
import ips103.app.domain.value.Page;
import ips103.app.domain.value.WorkdayType;
import ips103.app.persistence.memory.InMemoryCommandExecutor;
import ips103.app.persistence.memory.InMemoryUnitOfWork;
import ips103.app.service.auth.session.Principal;
import ips103.app.service.auth.session.Session;
import ips103.app.service.employee.EmployeeService;
import ips103.app.service.employee.impl.EmployeeServiceImpl;
import ips103.app.service.exceptions.AccessDeniedException;
import ips103.app.service.exceptions.BusinessException;

/**
 * Unit tests of the employee use cases, run against an in-memory driven adapter
 * (no database).
 */
class EmployeeServiceTest {
    private static final List<DayOfWeek> WORKED_DAYS = List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY);
    private static final List<DayOfWeek> LATE_WORKED_DAYS = List.of(DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY);

    private InMemoryUnitOfWork work;
    private EmployeeServiceImpl service;
    private final Session session = new Session();

    @BeforeEach
    void setUp() {
        work = new InMemoryUnitOfWork();
        service = new EmployeeServiceImpl(new InMemoryCommandExecutor(work), session);
    }

    @Test
    void createsAnEmployeeWithItsWeeklySchedule() throws BusinessException {
        Employee created = service.createEmployee(employee(), schedule(WorkdayType.FULL_TIME));

        assertTrue(created.getId() > 0);
        assertEquals(1, created.getVersion());
        assertTrue(created.isActive());
        assertEquals(1, work.forEmployees().count());
        assertEquals(1, work.forSchedules().count());
        assertEquals(5, work.forSchedules().findById(created.getScheduleId()).orElseThrow().getPeriods().size());
    }

    @Test
    void employsAPersonWhoIsAlreadyAMember() throws BusinessException {
        Member member = new Member();
        member.setNif("12345678Z");
        member.setName("Ada");
        member.setSurname("King");
        member.setEmail("ada.king@example.com");
        member.setAddressLine1("Ockham Park");
        work.forMembers().save(member);

        Employee created = service.createEmployee(employee(), schedule(WorkdayType.FULL_TIME));

        assertEquals(member.getPersonId(), created.getPersonId(), "the member and the employee are one person");
        assertEquals("Lovelace", work.forMembers().findById(member.getId()).orElseThrow().getSurname(),
                "the member reads the personal data the employee was created with");
    }

    @Test
    void showsTheStaffToAnOperatorByNameOnly() throws BusinessException {
        CompositionRoot root = new CompositionRoot(new InMemoryCommandExecutor(work));
        Employee created = service.createEmployee(employee(), schedule(WorkdayType.FULL_TIME));
        root.session.login(Principal.fromEmployee(new User(1, 1, created.getPersonId(), "op", User.Role.OPERATOR),
                created.getId()));

        assertEquals(List.of(new EmployeeService.Colleague(created.getId(), created.getName(), created.getSurname())),
                root.employees.listColleagues());
        assertEquals(AccessDeniedException.Reason.NOT_GRANTED, assertThrows(AccessDeniedException.class,
                () -> root.employees.listActiveEmployees()).reason(), "NIF, email and address are for the admin");
    }

    @Test
    void returnsTheEmployeeOfTheSession() throws BusinessException {
        Employee created = service.createEmployee(employee(), schedule(WorkdayType.FULL_TIME));
        session.login(Principal.fromEmployee(new User(1, 1, 0, "user", User.Role.OPERATOR), created.getId()));

        assertEquals(created.getId(), service.currentEmployee().getId());
    }

    @Test
    void rejectsAnInactiveEmployeeOfTheSession() throws BusinessException {
        Employee created = service.createEmployee(employee(), schedule(WorkdayType.FULL_TIME));
        service.deleteEmployee(created.getId());
        session.login(Principal.fromEmployee(new User(1, 1, 0, "user", User.Role.OPERATOR), created.getId()));

        assertThrows(BusinessException.class, () -> service.currentEmployee());
    }

    @Test
    void rejectsAnEmployeeOfTheSessionWithoutASession() {
        assertThrows(AccessDeniedException.class, () -> service.currentEmployee());
    }

    @Test
    void rejectsAnEmployeeWithANifThatAlreadyExists() throws BusinessException {
        Employee first = employee();
        service.createEmployee(first, schedule(WorkdayType.FULL_TIME));
        Employee another = employee();
        another.setName("Grace");

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.createEmployee(another, schedule(WorkdayType.PART_TIME)));

        assertEquals(List.of("nif: employee.nif.duplicated", "email: employee.email.duplicated"),
                error.validation().orElseThrow().errors().stream()
                        .map(rule -> rule.property() + ": " + rule.code()).toList());
        assertEquals(1, work.forEmployees().count(), "the new employee is not stored");
        assertEquals(1, work.forSchedules().count(), "its schedule is not stored either");
    }

    @Test
    void rejectsChangingTheNifOfAnEmployeeToOneThatAlreadyExists() throws BusinessException {
        Employee first = service.createEmployee(employee(), schedule(WorkdayType.FULL_TIME));
        Employee other = employee();
        other.setNif("11111111H");
        other.setEmail("ada@other.com");
        Employee second = service.createEmployee(other, schedule(WorkdayType.PART_TIME));
        Employee data = employee();
        data.setId(second.getId());

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.editEmployee(data, schedule(WorkdayType.PART_TIME)));

        // 'data' holds the nif and the email of the first employee, so both clash.
        assertEquals(List.of("nif: employee.nif.duplicated", "email: employee.email.duplicated"),
                error.validation().orElseThrow().errors().stream()
                        .map(rule -> rule.property() + ": " + rule.code()).toList());
        assertEquals("11111111H", work.forEmployees().findById(second.getId()).orElseThrow().getNif(),
                "the nif of the employee is not changed");
        assertEquals(first.getNif(), work.forEmployees().findById(first.getId()).orElseThrow().getNif());
    }

    @Test
    void rejectsAnEmployeeWithABlankNif() {
        Employee employee = employee();
        employee.setNif(" ");

        assertThrows(BusinessException.class, () -> service.createEmployee(employee, schedule(WorkdayType.FULL_TIME)));
        assertEquals(0, work.forEmployees().count());
        assertEquals(0, work.forSchedules().count());
    }

    @Test
    void rejectsAnEmployeeWithABlankName() {
        Employee employee = employee();
        employee.setName(" ");

        assertThrows(BusinessException.class, () -> service.createEmployee(employee, schedule(WorkdayType.FULL_TIME)));
        assertEquals(0, work.forEmployees().count());
    }

    @Test
    void rejectsAnEmployeeWithoutWorkdayType() {
        Schedule schedule = new Schedule();
        schedule.setPeriods(weekPeriods(WorkdayType.FULL_TIME));

        assertThrows(BusinessException.class, () -> service.createEmployee(employee(), schedule));
        assertEquals(0, work.forEmployees().count());
    }

    @Test
    void rejectsAnEmployeeWithoutWorkPeriods() {
        assertThrows(BusinessException.class, () -> service.createEmployee(employee(), new Schedule()));
        assertEquals(0, work.forEmployees().count());
        assertEquals(0, work.forSchedules().count());
    }

    @Test
    void rejectsAScheduleWhoseDaysDoNotTotalTheWorkdayHours() {
        Schedule schedule = new Schedule();
        schedule.setWorkdayType(WorkdayType.FULL_TIME);
        schedule.setPeriods(weekPeriods(WorkdayType.PART_TIME));

        assertThrows(BusinessException.class, () -> service.createEmployee(employee(), schedule));
        assertEquals(0, work.forSchedules().count());
    }

    @Test
    void updatesTheEmployeeAndReplacesItsSchedule() throws BusinessException {
        Employee created = service.createEmployee(employee(), schedule(WorkdayType.FULL_TIME));
        Employee data = employee();
        data.setId(created.getId());
        data.setSurname("Byron");

        Employee updated = service.editEmployee(data, schedule(WorkdayType.PART_TIME));

        assertEquals("Byron", updated.getSurname());
        assertEquals(2, updated.getVersion());
        assertEquals(WorkdayType.PART_TIME,
                work.forSchedules().findById(updated.getScheduleId()).orElseThrow().getWorkdayType());
        assertEquals(5, work.forSchedules().findById(updated.getScheduleId()).orElseThrow().getPeriods().size());
        assertEquals(1, work.forEmployees().count());
        assertEquals(1, work.forSchedules().count());
    }

    @Test
    void rejectsAScheduleThatLeavesTheTeamUncovered() throws BusinessException {
        Employee morning = teamCoveringTheWeek().get(0);

        Employee data = employee();
        data.setId(morning.getId());
        Schedule lateStart = scheduleOver(WORKED_DAYS, LocalTime.of(10, 0), LocalTime.of(18, 0),
                WorkdayType.FULL_TIME);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.editEmployee(data, lateStart));

        assertEquals(List.of("coverage: workTeam.coverage.monday"),
                error.validation().orElseThrow().errors().stream()
                        .map(rule -> rule.property() + ": " + rule.code()).toList());
        assertEquals(LocalTime.of(8, 0), work.forSchedules().findById(morning.getScheduleId())
                .orElseThrow().getPeriods().get(0).getStart(), "the previous schedule is kept");
    }

    @Test
    void keepsTheTeamOfTheEmployeeWhenItIsEdited() throws BusinessException {
        Employee morning = teamCoveringTheWeek().get(0);
        Employee data = employee();
        data.setId(morning.getId());
        data.setSurname("Byron");

        service.editEmployee(data, scheduleOver(WORKED_DAYS, LocalTime.of(8, 0), LocalTime.of(16, 0),
                WorkdayType.FULL_TIME));

        assertEquals(morning.getWorkTeamId(),
                work.forEmployees().findById(morning.getId()).orElseThrow().getWorkTeamId());
    }

    @Test
    void rejectsUpdatingAnEmployeeThatDoesNotExist() {
        Employee data = employee();
        data.setId(99);

        assertThrows(BusinessException.class, () -> service.editEmployee(data, schedule(WorkdayType.FULL_TIME)));
    }

    @Test
    void rejectsAnUpdateWithInvalidDataAndKeepsThePreviousData() throws BusinessException {
        Employee created = service.createEmployee(employee(), schedule(WorkdayType.FULL_TIME));
        Employee data = employee();
        data.setId(created.getId());
        data.setNif(" ");

        assertThrows(BusinessException.class, () -> service.editEmployee(data, schedule(WorkdayType.FULL_TIME)));

        Employee stored = work.forEmployees().findById(created.getId()).orElseThrow();
        assertEquals("12345678Z", stored.getNif());
        assertEquals(1, stored.getVersion());
    }

    @Test
    void deRegistersAnEmployee() throws BusinessException {
        Employee created = service.createEmployee(employee(), schedule(WorkdayType.FULL_TIME));

        Employee deleted = service.deleteEmployee(created.getId());

        assertFalse(deleted.isActive());
        assertEquals(2, deleted.getVersion());
        assertFalse(work.forEmployees().findById(created.getId()).orElseThrow().isActive());
        assertEquals(1, work.forEmployees().count());
    }

    @Test
    void rejectsDeletingAnEmployeeThatDoesNotExist() {
        assertThrows(BusinessException.class, () -> service.deleteEmployee(99));
        assertEquals(0, work.forEmployees().count());
    }

    // @Test
    // Right now there is no rehire action.
    void rehiresADeRegisteredEmployeeWhenCreatingWithItsNif() throws BusinessException {
        Employee created = service.createEmployee(employee(), schedule(WorkdayType.FULL_TIME));
        service.deleteEmployee(created.getId());
        Employee data = employee();
        data.setName("Grace");

        Employee rehired = service.createEmployee(data, schedule(WorkdayType.PART_TIME));

        assertEquals(created.getId(), rehired.getId(), "the de-registered employee is reused");
        assertTrue(rehired.isActive());
        assertEquals("Grace", work.forEmployees().findById(created.getId()).orElseThrow().getName());
        assertEquals(1, work.forEmployees().count(), "no second employee is created");
        assertEquals(1, work.forSchedules().count(), "the schedule is reused");
        assertEquals(WorkdayType.PART_TIME,
                work.forSchedules().findById(rehired.getScheduleId()).orElseThrow().getWorkdayType());
        assertEquals(5, work.forSchedules().findById(rehired.getScheduleId()).orElseThrow().getPeriods().size());
    }

    @Test
    void reactivatesTheEmployeeWhenItIsEdited() throws BusinessException {
        Employee created = service.createEmployee(employee(), schedule(WorkdayType.FULL_TIME));
        service.deleteEmployee(created.getId());
        Employee data = employee();
        data.setId(created.getId());
        data.setSurname("Byron");

        Employee edited = service.editEmployee(data, schedule(WorkdayType.FULL_TIME));

        assertTrue(edited.isActive());
        assertEquals("Byron", edited.getSurname());
        assertTrue(work.forEmployees().findById(created.getId()).orElseThrow().isActive());
    }

    @Test
    void rejectsDeletingAnEmployeeThatIsAlreadyDeRegistered() throws BusinessException {
        Employee created = service.createEmployee(employee(), schedule(WorkdayType.FULL_TIME));
        service.deleteEmployee(created.getId());

        assertThrows(BusinessException.class, () -> service.deleteEmployee(created.getId()));

        Employee stored = work.forEmployees().findById(created.getId()).orElseThrow();
        assertFalse(stored.isActive());
        assertEquals(2, stored.getVersion());
    }

    @Test
    void readsTheDataOfAnEmployee() throws BusinessException {
        Employee created = service.createEmployee(employee(), schedule(WorkdayType.FULL_TIME));

        Employee found = service.employee(created.getId());

        assertEquals("12345678Z", found.getNif());
        assertEquals("Ada", found.getName());
        assertEquals("Lovelace", found.getSurname());
        assertEquals("ada@example.com", found.getEmail());
        assertEquals("Baker Street 221B", found.getAddressLine1());
        assertEquals("Flat 2", found.getAddressLine2());
    }

    @Test
    void pagesTheEmployees() throws BusinessException {
        service.createEmployee(employee(), schedule(WorkdayType.FULL_TIME));
        Employee other = employee();
        other.setNif("11111111H");
        other.setEmail("other@example.com");
        service.createEmployee(other, schedule(WorkdayType.PART_TIME));

        EmployeeCriteria criteria = new EmployeeCriteria();
        Page<Employee> first = service.pageOfEmployees(criteria, 0, 1);

        assertEquals(1, first.getContent().size());
        assertEquals(0, first.getNumber());
        assertEquals(1, first.getSize());
        assertEquals(2, first.getTotalElements());
        assertEquals(2, first.totalPages());
        assertFalse(first.hasPrevious());
        assertTrue(first.hasNext());

        Page<Employee> second = service.pageOfEmployees(criteria, 1, 1);

        assertEquals(1, second.getContent().size());
        assertTrue(second.hasPrevious());
        assertFalse(second.hasNext());
    }

    @Test
    void searchesAndFiltersTheEmployees() throws BusinessException {
        service.createEmployee(employee(), schedule(WorkdayType.FULL_TIME));
        Employee other = employee();
        other.setNif("11111111H");
        other.setName("Grace");
        other.setEmail("grace@example.com");
        service.createEmployee(other, schedule(WorkdayType.PART_TIME));

        EmployeeCriteria byName = new EmployeeCriteria();
        byName.setText("gra");
        Page<Employee> found = service.pageOfEmployees(byName, 0, 10);

        assertEquals(1, found.getTotalElements());
        assertEquals("Grace", found.getContent().get(0).getName());

        EmployeeCriteria partTime = new EmployeeCriteria();
        partTime.setWorkdayType(Optional.of(WorkdayType.PART_TIME));
        assertEquals(1, service.pageOfEmployees(partTime, 0, 10).getTotalElements());
    }

    @Test
    void sortsTheEmployees() throws BusinessException {
        service.createEmployee(employee(), schedule(WorkdayType.FULL_TIME));
        Employee other = employee();
        other.setNif("11111111H");
        other.setName("Grace");
        other.setEmail("grace@example.com");
        service.createEmployee(other, schedule(WorkdayType.PART_TIME));

        EmployeeCriteria criteria = new EmployeeCriteria();
        criteria.setSort(EmployeeCriteria.SortableColumns.NAME);
        criteria.setAscending(false);

        Page<Employee> page = service.pageOfEmployees(criteria, 0, 10);

        assertEquals("Grace", page.getContent().get(0).getName());
        assertEquals("Ada", page.getContent().get(1).getName());
    }

    @Test
    void filtersTheEmployeesByStatus() throws BusinessException {
        Employee created = service.createEmployee(employee(), schedule(WorkdayType.FULL_TIME));
        service.deleteEmployee(created.getId());

        EmployeeCriteria inactive = new EmployeeCriteria();
        inactive.setStatus(EmployeeCriteria.Status.INACTIVE);
        assertEquals(1, service.pageOfEmployees(inactive, 0, 10).getTotalElements());

        EmployeeCriteria active = new EmployeeCriteria();
        active.setStatus(EmployeeCriteria.Status.ACTIVE);
        assertEquals(0, service.pageOfEmployees(active, 0, 10).getTotalElements());
    }

    @Test
    void rejectsReadingAnEmployeeThatDoesNotExist() {
        assertThrows(BusinessException.class, () -> service.employee(99));
        assertThrows(BusinessException.class, () -> service.scheduleOfEmployee(99));
    }

    @Test
    void readsTheWeeklyScheduleOfAnEmployeeWithItsWorkPeriods() throws BusinessException {
        Employee created = service.createEmployee(employee(), schedule(WorkdayType.PART_TIME));

        Schedule schedule = service.scheduleOfEmployee(created.getId());

        assertEquals(WorkdayType.PART_TIME, schedule.getWorkdayType());
        assertEquals(5, schedule.getPeriods().size());
        assertEquals(DayOfWeek.MONDAY, schedule.getPeriods().get(0).getDay());
        assertEquals(created.getScheduleId(), schedule.getId());
    }

    private static Employee employee() {
        Employee employee = new Employee();
        employee.setNif("12345678Z");
        employee.setName("Ada");
        employee.setSurname("Lovelace");
        employee.setEmail("ada@example.com");
        employee.setAddressLine1("Baker Street 221B");
        employee.setAddressLine2("Flat 2");
        return employee;
    }

    private static Employee employee(String nif, String name, String email) {
        Employee employee = employee();
        employee.setNif(nif);
        employee.setName(name);
        employee.setEmail(email);
        return employee;
    }

    private static Schedule scheduleOver(List<DayOfWeek> days, LocalTime start, LocalTime end,
            WorkdayType workdayType) {
        Schedule schedule = new Schedule();
        schedule.setWorkdayType(workdayType);
        List<WorkPeriod> periods = new ArrayList<>();
        for (DayOfWeek day : days)
            periods.add(new WorkPeriod(0, 0, 0, day, start, end));
        schedule.setPeriods(periods);
        return schedule;
    }

    private List<Employee> teamCoveringTheWeek() throws BusinessException {
        Employee morning = service.createEmployee(employee(),
                scheduleOver(WORKED_DAYS, LocalTime.of(8, 0), LocalTime.of(16, 0), WorkdayType.FULL_TIME));
        Employee evening = service.createEmployee(employee("11111111H", "Grace", "grace@example.com"),
                scheduleOver(WORKED_DAYS, LocalTime.of(16, 0), LocalTime.of(20, 0), WorkdayType.PART_TIME));
        Employee lateMorning = service.createEmployee(employee("22222222J", "Linus", "linus@example.com"),
                scheduleOver(LATE_WORKED_DAYS, LocalTime.of(8, 0), LocalTime.of(16, 0), WorkdayType.FULL_TIME));
        Employee lateEvening = service.createEmployee(employee("33333333P", "Barbara", "barbara@example.com"),
                scheduleOver(LATE_WORKED_DAYS, LocalTime.of(16, 0), LocalTime.of(20, 0), WorkdayType.PART_TIME));
        assignToTeam(morning, evening, lateMorning, lateEvening);
        return List.of(morning, evening, lateMorning, lateEvening);
    }

    private void assignToTeam(Employee... employees) {
        long teamId = work.forWorkTeams().create("Front desk");
        for (Employee employee : employees) {
            employee.setWorkTeamId(teamId);
            work.forEmployees().update(employee);
        }
    }

    private static Schedule schedule(WorkdayType workdayType) {
        Schedule schedule = new Schedule();
        schedule.setWorkdayType(workdayType);
        schedule.setPeriods(weekPeriods(workdayType));
        return schedule;
    }

    private static List<WorkPeriod> weekPeriods(WorkdayType workdayType) {
        LocalTime start = LocalTime.of(8, 0);
        LocalTime end = start.plusHours(workdayType.hoursPerDay());
        List<WorkPeriod> periods = new ArrayList<>();
        for (DayOfWeek day : WORKED_DAYS)
            periods.add(new WorkPeriod(0, 0, 0, day, start, end));
        return periods;
    }
}
