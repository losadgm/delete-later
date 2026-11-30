package ips103.app.service.course;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Course;
import ips103.app.domain.entity.Employee;
import ips103.app.service.exceptions.BusinessException;

/**
 * Administrator use cases for the courses of the club.
 *
 * <p>
 * Any operation can also fail with {@link ips103.app.service.exceptions.UnexpectedException} if the data
 * layer fails.
 */
public interface CourseService {

    /**
     * Places a facility has left for a course, out of its capacity.
     *
     * @param free     places left at the busiest moment of the sessions.
     * @param capacity capacity of the facility.
     */
    record FreePlaces(int free, int capacity) {
    }

    /**
     * Creates a course. It must break none of the rules of a course, start today
     * or later, take place in an existing facility with a capacity set that holds
     * it, have as coach an existing active employee who works every session and
     * gives no other course at that time, and have a name no other course has.
     * The facility must also hold it together with the courses next to it: those
     * whose sessions overlap with its own or are closer than the margin. The
     * bookings of the facility that share time with a session are cancelled.
     *
     * @param course course to create, with everything the administrator chose.
     * @return the created course, with its id and version.
     * @throws BusinessException if the course breaks a rule; every broken rule
     *                           is reported.
     */
    Course create(Course course) throws BusinessException;

    /**
     * Lists the courses of every facility that run some day between two dates.
     *
     * @param from first day, included.
     * @param to   last day, included.
     * @return the courses with their days, by the time of their sessions.
     * @throws BusinessException if the session cannot see them.
     */
    List<Course> listBetween(LocalDate from, LocalDate to) throws BusinessException;

    /**
     * Counts the places the facility of a course being written has left at the
     * time of its sessions, with the same rule that creating it checks.
     *
     * @param course course as written so far.
     * @return the free places, empty while the course lacks valid dates, days,
     *         time or a facility with a capacity.
     * @throws BusinessException if the session cannot see them.
     */
    Optional<FreePlaces> freePlaces(Course course) throws BusinessException;

    /**
     * Finds the active employees who could give a course being written: they work
     * the whole of every session by their weekly schedule and give no other
     * course at that time, the same rules that creating it checks.
     *
     * @param course course as written so far.
     * @return the available employees, empty while the course lacks valid dates,
     *         days or time.
     * @throws BusinessException if the session cannot see them.
     */
    Optional<List<Employee>> availableCoaches(Course course) throws BusinessException;
}