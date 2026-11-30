package ips103.app.persistence.memory;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import ips103.app.domain.entity.Course;
import ips103.app.persistence.Courses;

/**
 * In-memory implementation of the {@link Courses} port.
 */
public final class InMemoryCourses implements Courses {
    private static final int INITIAL_VERSION = 1;

    private final Map<Long, Course> courses = new LinkedHashMap<>();
    private long nextId = 1;

    @Override public Optional<Course> findById(long courseId) {
        return Optional.ofNullable(courses.get(courseId)).map(InMemoryCourses::copy);
    }

    @Override public List<Course> findAvailable(LocalDate today) {
        return courses.values().stream().filter(c -> !c.getEndDate().isBefore(today))
                .sorted(Comparator.comparing(Course::getStartDate).thenComparing(Course::getName)
                        .thenComparingLong(Course::getId)).map(InMemoryCourses::copy).toList();
    }

    Snapshot snapshot() {
        Map<Long, Course> saved = new LinkedHashMap<>();
        courses.forEach((id, course) -> saved.put(id, copy(course)));
        return new Snapshot(saved, nextId);
    }

    void restore(Snapshot snapshot) {
        courses.clear();
        snapshot.courses().forEach((id, course) -> courses.put(id, copy(course)));
        nextId = snapshot.nextId();
    }

    record Snapshot(Map<Long, Course> courses, long nextId) { }

    /** {@inheritDoc} */
    @Override
    public void create(Course course) {
        assert course != null : "the course cannot be null";

        course.setId(nextId++);
        course.setVersion(INITIAL_VERSION);
        courses.put(course.getId(), copy(course));
    }

    /** {@inheritDoc} */
    @Override
    public boolean nameExists(String name) {
        return courses.values().stream().anyMatch(course -> course.getName().equalsIgnoreCase(name));
    }

    /** {@inheritDoc} */
    @Override
    public List<Course> findOverlapping(long facilityId, long coachId, LocalDate startDate, LocalDate endDate) {
        return courses.values().stream()
                .filter(course -> course.getFacilityId() == facilityId || course.getCoachId() == coachId)
                .filter(course -> runsBetween(course, startDate, endDate))
                .map(InMemoryCourses::copy)
                .toList();
    }

    /** {@inheritDoc} */
    @Override
    public List<Course> findOfCoach(long coachId) {
        return courses.values().stream().filter(course -> course.getCoachId() == coachId)
                .sorted(Comparator.comparing(Course::getStartDate).thenComparing(Course::getId).reversed())
                .map(InMemoryCourses::copy).toList();
    }

    @Override
    public List<Course> findBetween(LocalDate from, LocalDate to) {
        return courses.values().stream()
                .filter(course -> runsBetween(course, from, to))
                .sorted(Comparator.comparing(Course::getSessionStart).thenComparing(Course::getId))
                .map(InMemoryCourses::copy)
                .toList();
    }

    /**
     * Counts the stored courses, for the tests.
     *
     * @return how many courses are stored.
     */
    public int count() {
        return courses.size();
    }

    private static boolean runsBetween(Course course, LocalDate from, LocalDate to) {
        return !course.getStartDate().isAfter(to) && !course.getEndDate().isBefore(from);
    }

    /** Keeps its own copy, so a later change to the course does not reach the store. */
    private static Course copy(Course course) {
        Course copy = new Course();
        copy.setId(course.getId());
        copy.setVersion(course.getVersion());
        copy.setName(course.getName());
        copy.setMonthlyFeeCents(course.getMonthlyFeeCents());
        copy.setFacilityId(course.getFacilityId());
        copy.setCoachId(course.getCoachId());
        copy.setStartDate(course.getStartDate());
        copy.setEndDate(course.getEndDate());
        copy.setDays(EnumSet.noneOf(DayOfWeek.class));
        copy.getDays().addAll(course.getDays());
        copy.setSessionStart(course.getSessionStart());
        copy.setSessionHours(course.getSessionHours());
        copy.setCapacity(course.getCapacity());
        copy.setQuorum(course.getQuorum());
        return copy;
    }
}
