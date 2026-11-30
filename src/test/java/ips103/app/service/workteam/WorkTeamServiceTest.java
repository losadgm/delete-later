package ips103.app.service.workteam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.entity.User;
import ips103.app.domain.entity.WorkPeriod;
import ips103.app.domain.value.WorkdayType;
import ips103.app.persistence.memory.InMemoryCommandExecutor;
import ips103.app.persistence.memory.InMemoryUnitOfWork;
import ips103.app.service.auth.session.Principal;
import ips103.app.service.exceptions.AccessDeniedException;
import ips103.app.service.exceptions.BusinessException;

class WorkTeamServiceTest {
    private InMemoryUnitOfWork work;
    private CompositionRoot root;
    private Employee first;
    private Employee second;
    private Facility hall;
    private Facility pool;

    @BeforeEach
    void setUp() {
        work = new InMemoryUnitOfWork();
        root = new CompositionRoot(new InMemoryCommandExecutor(work));
        root.session.login(Principal.fromEmployee(new User(1, 1, 0, "user", User.Role.ADMIN), 1));
        first = employee("Alex", LocalTime.of(8, 0), LocalTime.of(12, 0), WorkdayType.PART_TIME);
        second = employee("Sam", LocalTime.of(12, 0), LocalTime.of(20, 0), WorkdayType.FULL_TIME);
        hall = facility("Sports hall");
        pool = facility("Pool");
    }

    @Test
    void createsTeamWithTwoEmployeesMultipleFacilitiesAndGeneratedIdentity() throws Exception {
        var created = root.workTeams.create(members(), List.of(hall.getId(), pool.getId()));
        assertTrue(created.id() > 0);
        assertTrue(work.forWorkTeams().nameExists(created.name()));
        assertEquals(created.id(), work.forEmployees().findById(first.getId()).orElseThrow().getWorkTeamId());
        assertEquals(created.id(), work.forEmployees().findById(second.getId()).orElseThrow().getWorkTeamId());
        assertEquals(created.id(), work.forFacilities().findById(hall.getId()).orElseThrow().getWorkTeamId());
        assertEquals(created.id(), work.forFacilities().findById(pool.getId()).orElseThrow().getWorkTeamId());
    }

    @Test
    void generatesDifferentNamesAndIdsForSeparateTeams() throws Exception {
        var created = root.workTeams.create(members(), List.of(hall.getId()));
        var third = employee("Jo", LocalTime.of(8, 0), LocalTime.of(12, 0), WorkdayType.PART_TIME);
        var fourth = employee("Lee", LocalTime.of(12, 0), LocalTime.of(20, 0), WorkdayType.FULL_TIME);
        var another = root.workTeams.create(List.of(third.getId(), fourth.getId()), List.of(pool.getId()));
        assertNotEquals(created.id(), another.id());
        assertNotEquals(created.name(), another.name());
    }

    @Test
    void requiresTwoDistinctEmployeesAndAtLeastOneFacility() {
        BusinessException error = assertThrows(BusinessException.class,
                () -> root.workTeams.create(List.of(first.getId(), first.getId()), List.of()));
        assertEquals(List.of("workTeam.members.minimum", "workTeam.facilities.minimum"), codes(error));
        assertUnassigned();
    }

    @ParameterizedTest
    @EnumSource(value = DayOfWeek.class, names = { "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY" })
    void rejectsAnyUncoveredOpeningDay(DayOfWeek missing) {
        for (Employee employee : List.of(first, second)) {
            Schedule schedule = work.forSchedules().findById(employee.getScheduleId()).orElseThrow();
            schedule.setPeriods(schedule.getPeriods().stream().filter(period -> period.getDay() != missing).toList());
            work.forSchedules().update(schedule);
        }
        BusinessException error = assertThrows(BusinessException.class,
                () -> root.workTeams.create(members(), List.of(hall.getId())));
        assertTrue(codes(error).contains("workTeam.coverage." + missing.name().toLowerCase(java.util.Locale.ROOT)));
        assertUnassigned();
    }

    @Test
    void zeroLengthShiftDoesNotProvideSaturdayCoverage() {
        Schedule schedule = work.forSchedules().findById(second.getScheduleId()).orElseThrow();
        schedule.getPeriods().stream().filter(period -> period.getDay() == DayOfWeek.SATURDAY)
                .forEach(period -> period.setEnd(period.getStart()));
        work.forSchedules().update(schedule);
        BusinessException error = assertThrows(BusinessException.class,
                () -> root.workTeams.create(members(), List.of(hall.getId())));
        assertTrue(codes(error).contains("workTeam.coverage.saturday"));
        assertUnassigned();
    }

    @Test
    void acceptsOverlappingFullTimeShiftsThatStillCoverTheDay() throws Exception {
        first = employee("Ivy", LocalTime.of(8, 0), LocalTime.of(16, 0), WorkdayType.FULL_TIME);
        second = employee("Max", LocalTime.of(12, 0), LocalTime.of(20, 0), WorkdayType.FULL_TIME);
        var created = root.workTeams.create(members(), List.of(hall.getId()));
        assertTrue(created.id() > 0);
        assertEquals(created.id(), work.forEmployees().findById(first.getId()).orElseThrow().getWorkTeamId());
        assertEquals(created.id(), work.forEmployees().findById(second.getId()).orElseThrow().getWorkTeamId());
    }

    @Test
    void rejectsADayWithAGapInTheMiddle() {
        second = employee("Max", LocalTime.of(16, 0), LocalTime.of(20, 0), WorkdayType.PART_TIME);
        BusinessException error = assertThrows(BusinessException.class,
                () -> root.workTeams.create(members(), List.of(hall.getId())));
        assertTrue(codes(error).contains("workTeam.coverage.monday"));
        assertUnassigned();
    }

    @Test
    void rejectsExistingEmployeeAndFacilityAssignmentsWithoutChangingThem() {
        long existingTeam = work.forWorkTeams().create("Existing");
        first.setWorkTeamId(existingTeam);
        work.forEmployees().update(first);
        hall.setWorkTeamId(existingTeam);
        work.forFacilities().updateTeam(hall);
        BusinessException error = assertThrows(BusinessException.class,
                () -> root.workTeams.create(members(), List.of(hall.getId())));
        assertTrue(codes(error).contains("workTeam.members.assigned"));
        assertTrue(codes(error).contains("workTeam.facilities.assigned"));
        assertEquals(existingTeam, work.forEmployees().findById(first.getId()).orElseThrow().getWorkTeamId());
        assertEquals(existingTeam, work.forFacilities().findById(hall.getId()).orElseThrow().getWorkTeamId());
        assertNull(work.forEmployees().findById(second.getId()).orElseThrow().getWorkTeamId());
    }

    @Test
    void rejectsInactiveAndMissingEmployeesAndMissingFacilities() {
        first.setActive(false);
        work.forEmployees().update(first);
        BusinessException error = assertThrows(BusinessException.class,
                () -> root.workTeams.create(List.of(first.getId(), 999L), List.of(999L)));
        assertTrue(codes(error).contains("workTeam.members.unavailable"));
        assertTrue(codes(error).contains("workTeam.facilities.unavailable"));
        assertUnassigned();
    }

    @Test
    void requiresAdministratorAtServiceBoundary() {
        root.session.logout();
        assertThrows(AccessDeniedException.class, () -> root.workTeams.create(members(), List.of(hall.getId())));
        root.session.login(Principal.fromEmployee(new User(2, 1, 0, "user", User.Role.OPERATOR), first.getId()));
        assertThrows(AccessDeniedException.class, () -> root.workTeams.create(members(), List.of(hall.getId())));
        assertUnassigned();
    }

    private List<Long> members() {
        return List.of(first.getId(), second.getId());
    }

    private List<String> codes(BusinessException error) {
        return error.validation().orElseThrow().errors().stream().map(rule -> rule.code()).toList();
    }

    private void assertUnassigned() {
        assertNull(work.forEmployees().findById(first.getId()).orElseThrow().getWorkTeamId());
        assertNull(work.forFacilities().findById(hall.getId()).orElseThrow().getWorkTeamId());
    }

    private Employee employee(String name, LocalTime start, LocalTime end, WorkdayType workdayType) {
        Schedule schedule = new Schedule();
        schedule.setWorkdayType(workdayType);
        schedule.setPeriods(new ArrayList<>());
        for (DayOfWeek day : DayOfWeek.values()) {
            if (day != DayOfWeek.SUNDAY) {
                WorkPeriod period = new WorkPeriod();
                period.setDay(day);
                period.setStart(start);
                period.setEnd(end);
                schedule.getPeriods().add(period);
            }
        }
        work.forSchedules().save(schedule);
        Employee employee = new Employee();
        employee.setName(name);
        employee.setSurname("Smith");
        employee.setNif(name + "-NIF");
        employee.setEmail(name + "@example.com");
        employee.setAddressLine1("Street 1");
        employee.setScheduleId(schedule.getId());
        employee.setActive(true);
        return work.forEmployees().save(employee);
    }

    private Facility facility(String name) {
        Facility facility = new Facility();
        facility.setName(name);
        return work.forFacilities().add(facility);
    }
}
