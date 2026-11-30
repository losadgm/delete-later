package ips103.app.persistence;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Course;

/**
 * Access to the courses of the club, each one with its days of the week.
 */
public interface Courses {

    /** Finds a course with its weekdays, including courses that have ended. */
    Optional<Course> findById(long courseId);

    /** Courses ending on/after today, ordered by start date, name, then ID. */
    List<Course> findAvailable(LocalDate today);

    /**
     * Saves a new course with its days of the week.
     *
     * @param course course to save; its id and version are assigned to it.
     */
    void create(Course course);

    /**
     * Tells whether a course already has a name, whatever the case of its letters.
     *
     * @param name name to look for.
     * @return {@code true} if a course has that name.
     */
    boolean nameExists(String name);

    /**
     * Returns the courses that take place in a facility or are given by a coach,
     * and run some day between two dates, with their days of the week.
     *
     * @param facilityId id of the facility.
     * @param coachId    id of the coach.
     * @param startDate  first day, included.
     * @param endDate    last day, included.
     * @return the courses, in the order they were created.
     */
    List<Course> findOverlapping(long facilityId, long coachId, LocalDate startDate, LocalDate endDate);

    /**
     * Returns every course that runs some day between two dates, with its days of
     * the week.
     *
     * @param from first day, included.
     * @param to   last day, included.
     * @return the courses, by the time of their sessions.
     */
    List<Course> findBetween(LocalDate from, LocalDate to);

    /**
     * Finds the courses an employee gives or gave, without their weekdays.
     *
     * @param coachId id of the employee.
     * @return the courses, the latest first, empty if there are none.
     */
    List<Course> findOfCoach(long coachId);
}
