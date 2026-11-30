package ips103.app.service.course;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Course;
import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.User;
import ips103.app.domain.validation.ValidationError;
import ips103.app.persistence.memory.InMemoryCommandExecutor;
import ips103.app.persistence.memory.InMemoryUnitOfWork;
import ips103.app.service.auth.session.Principal;
import ips103.app.service.exceptions.AccessDeniedException;
import ips103.app.service.exceptions.BusinessException;

/**
 * Unit tests of the creation of a course, run against the in-memory adapter.
 */
class CourseServiceTest {
    /** A Monday at noon. */
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 16, 12, 0);

    private InMemoryUnitOfWork work;
    private CompositionRoot root;
    private Facility gym;
    private Employee coach;

    @BeforeEach
    void setUp() {
        work = new InMemoryUnitOfWork();
        root = new CompositionRoot(new InMemoryCommandExecutor(work));
        root.clock.set(NOW, ZoneId.systemDefault());
        root.session.login(Principal.fromEmployee(new User(1, 1, 0, "admin", User.Role.ADMIN), 1));
        gym = facility("Gym", 20);
        coach = employee("Alex");
    }

    @Test
    void createsACourseAndGivesItAnId() throws Exception {
        Course created = root.courses.create(course());

        assertTrue(created.getId() > 0);
        assertEquals(1, created.getVersion());
        assertEquals(1, work.forCourses().count());
    }

    @Test
    void acceptsACourseThatStartsTodayLater() throws Exception {
        Course course = course();
        course.setStartDate(NOW.toLocalDate());
        course.setSessionStart(LocalTime.of(13, 0));

        assertTrue(root.courses.create(course).getId() > 0);
    }

    @Test
    void acceptsACapacityEqualToTheCapacityOfTheFacility() throws Exception {
        Course course = course();
        course.setCapacity(20);

        assertTrue(root.courses.create(course).getId() > 0);
    }

    @Test
    void rejectsACourseThatStartsInThePast() {
        Course course = course();
        course.setStartDate(NOW.toLocalDate().minusDays(1));

        assertRejected(course, "course.startDate.past");
    }

    @Test
    void rejectsACourseThatStartsTodayEarlier() {
        Course course = course();
        course.setStartDate(NOW.toLocalDate());
        course.setSessionStart(LocalTime.of(11, 0));

        assertRejected(course, "course.sessionStart.past");
    }

    @Test
    void rejectsACourseWithoutName() {
        Course course = course();
        course.setName(" ");

        assertRejected(course, "course.name.required");
    }

    @Test
    void rejectsAFacilityThatDoesNotExist() {
        Course course = course();
        course.setFacilityId(999);

        assertRejected(course, "course.facility.missing");
    }

    @Test
    void rejectsAFacilityWithoutCapacity() {
        Course course = course();
        course.setFacilityId(facility("Pool", null).getId());

        assertRejected(course, "course.facility.noCapacity");
    }

    @Test
    void rejectsACapacityAboveTheCapacityOfTheFacility() {
        Course course = course();
        course.setCapacity(21);

        assertRejected(course, "course.capacity.exceedsFacility");
    }

    @Test
    void rejectsACoachThatDoesNotExist() {
        Course course = course();
        course.setCoachId(999);

        assertRejected(course, "course.coach.unavailable");
    }

    @Test
    void rejectsACoachWhoIsNotActive() {
        coach.setActive(false);
        work.forEmployees().update(coach);

        assertRejected(course(), "course.coach.unavailable");
    }

    @Test
    void rejectsANameAnotherCourseHasWhateverTheCase() throws Exception {
        root.courses.create(course());
        Course another = course();
        another.setName("YOGA");

        BusinessException error = assertThrows(BusinessException.class, () -> root.courses.create(another));

        assertEquals(List.of("course.name.duplicated"), codes(error));
        assertEquals(1, work.forCourses().count());
    }

    @Test
    void requiresAnAdministrator() {
        root.session.logout();
        assertThrows(AccessDeniedException.class, () -> root.courses.create(course()));

        root.session.login(Principal.fromEmployee(new User(2, 1, 0, "operator", User.Role.OPERATOR), coach.getId()));
        assertThrows(AccessDeniedException.class, () -> root.courses.create(course()));
        assertEquals(0, work.forCourses().count());
    }

    private void assertRejected(Course course, String code) {
        BusinessException error = assertThrows(BusinessException.class, () -> root.courses.create(course));

        assertEquals(List.of(code), codes(error));
        assertEquals(0, work.forCourses().count(), "nothing is saved when a rule is broken");
    }

    private static List<String> codes(BusinessException error) {
        return error.validation().orElseThrow().errors().stream().map(ValidationError::code).toList();
    }

    /** A course that breaks no rule: a Yoga course that starts next Monday. */
    private Course course() {
        Course course = new Course();
        course.setName("Yoga");
        course.setMonthlyFeeCents(2800);
        course.setFacilityId(gym.getId());
        course.setCoachId(coach.getId());
        course.setStartDate(NOW.toLocalDate().plusDays(7));
        course.setEndDate(NOW.toLocalDate().plusMonths(3));
        course.setDays(EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY));
        course.setSessionStart(LocalTime.of(9, 0));
        course.setSessionHours(1);
        course.setCapacity(10);
        course.setQuorum(3);
        return course;
    }

    private Facility facility(String name, Integer capacity) {
        Facility facility = new Facility();
        facility.setName(name);
        facility.setCapacity(capacity);
        return work.forFacilities().add(facility);
    }

    private Employee employee(String name) {
        Employee employee = new Employee();
        var schedule = new ips103.app.domain.entity.Schedule();
        schedule.setWorkdayType(ips103.app.domain.value.WorkdayType.FULL_TIME);
        for (DayOfWeek day : EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY))
            schedule.getPeriods().add(new ips103.app.domain.entity.WorkPeriod(0, 0, 0, day,
                    LocalTime.of(8, 0), LocalTime.of(16, 0)));
        employee.setScheduleId(work.forSchedules().save(schedule).getId());
        employee.setName(name);
        employee.setSurname("Smith");
        employee.setNif(name + "-NIF");
        employee.setEmail(name + "@example.com");
        employee.setAddressLine1("Street 1");
        return work.forEmployees().save(employee);
    }
}
