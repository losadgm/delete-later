package ips103.app.persistence.sql.impl;

import java.sql.Connection;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Course;
import ips103.app.persistence.Courses;
import ips103.app.persistence.sql.impl.gateway.CourseDayGateway;
import ips103.app.persistence.sql.impl.gateway.CourseGateway;

/**
 * Implementation of the {@link Courses} contract over the database.
 */
public final class SqlCourses implements Courses {
    private final Connection connection;
    private final CourseGateway courses = new CourseGateway();
    private final CourseDayGateway days = new CourseDayGateway();

    /**
     * Creates the repository bound to an open connection.
     *
     * @param connection open connection of the transaction in progress.
     */
    public SqlCourses(Connection connection) {
        assert connection != null : "connection cannot be null";
        this.connection = connection;
    }

    @Override
    public Optional<Course> findById(long courseId) {
        return courses.findById(connection, courseId).map(course -> {
            course.setDays(days.findByCourse(connection, course.getId()));
            return course;
        });
    }

    @Override
    public List<Course> findAvailable(LocalDate today) {
        return withDays(courses.findAvailable(connection, today));
    }

    /** {@inheritDoc} */
    @Override
    public void create(Course course) {
        assert course != null : "the course cannot be null";

        long id = courses.insert(connection, course);
        for (DayOfWeek day : course.getDays())
            days.insert(connection, id, day);
    }

    /** {@inheritDoc} */
    @Override
    public boolean nameExists(String name) {
        return courses.nameExists(connection, name);
    }

    /** {@inheritDoc} */
    @Override
    public List<Course> findOverlapping(long facilityId, long coachId, LocalDate startDate, LocalDate endDate) {
        return withDays(courses.findOverlapping(connection, facilityId, coachId, startDate, endDate));
    }

    /** {@inheritDoc} */
    @Override
    public List<Course> findBetween(LocalDate from, LocalDate to) {
        return withDays(courses.findBetween(connection, from, to));
    }

    @Override
    public List<Course> findOfCoach(long coachId) {
        return courses.findOfCoach(connection, coachId);
    }

    private List<Course> withDays(List<Course> found) {
        for (Course course : found)
            course.setDays(days.findByCourse(connection, course.getId()));
        return found;
    }
}
