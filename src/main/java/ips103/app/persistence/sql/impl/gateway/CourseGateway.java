package ips103.app.persistence.sql.impl.gateway;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.apache.commons.dbutils.QueryRunner;
import org.apache.commons.dbutils.ResultSetHandler;
import org.apache.commons.dbutils.handlers.ScalarHandler;

import ips103.app.domain.entity.Course;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.utils.SqlQueries;
import lombok.SneakyThrows;

/**
 * Table Data Gateway of the {@code Courses} table.
 */
public class CourseGateway {
    private static final int INITIAL_VERSION = 1;

    private static final String SQL_INSERT = SqlQueries.get("course.insert");
    private static final String SQL_NAME_EXISTS = SqlQueries.get("course.nameExists");
    private static final String SQL_FIND_OVERLAPPING = SqlQueries.get("course.findOverlapping");
    private static final String SQL_FIND_BETWEEN = SqlQueries.get("course.findBetween");
    private static final String SQL_FIND_OF_COACH = SqlQueries.get("course.findOfCoach");

    private final QueryRunner runner = new QueryRunner();

    /** Finds one course, without its weekdays. */
    @SneakyThrows
    public Optional<Course> findById(Connection connection, long id) {
        return runner.query(connection, SqlQueries.get("course.findById"), rows(), id).stream().findFirst();
    }

    /** Lists courses ending today or later, without their weekdays. */
    @SneakyThrows
    public List<Course> findAvailable(Connection connection, LocalDate today) {
        return runner.query(connection, SqlQueries.get("course.findAvailable"), rows(), today.toString());
    }

    /**
     * Inserts a course, without its days of the week.
     *
     * @param connection open transaction connection.
     * @param course     course to insert; its id and version are assigned to it.
     * @return the id generated for the course.
     * @throws PersistenceException if the database generates no id.
     */
    @SneakyThrows
    public long insert(Connection connection, Course course) {
        assert course != null : "the course cannot be null";

        Number id = runner.insert(connection, SQL_INSERT, new ScalarHandler<Number>(), course.getName(),
                course.getMonthlyFeeCents(), course.getStartDate().toString(), course.getEndDate().toString(),
                course.getFacilityId(), course.getCoachId(), course.getSessionStart().toString(),
                course.getSessionHours(), course.getCapacity(), course.getQuorum());
        if (id == null)
            throw new PersistenceException("The database did not generate an id for the course");
        course.setId(id.longValue());
        course.setVersion(INITIAL_VERSION);
        return id.longValue();
    }

    /**
     * Tells whether a course has a name, whatever the case of its letters.
     *
     * @param connection open transaction connection.
     * @param name       name to look for.
     * @return {@code true} if a course has that name.
     */
    @SneakyThrows
    public boolean nameExists(Connection connection, String name) {
        assert name != null : "the name cannot be null";

        return runner.query(connection, SQL_NAME_EXISTS, new ScalarHandler<Number>(), name).longValue() > 0;
    }

    /**
     * Returns the courses of a facility or a coach that run some day between two
     * dates, without their days of the week.
     *
     * @param connection open transaction connection.
     * @param facilityId id of the facility.
     * @param coachId    id of the coach.
     * @param startDate  first day, included.
     * @param endDate    last day, included.
     * @return the courses, in the order they were created.
     */
    @SneakyThrows
    public List<Course> findOverlapping(Connection connection, long facilityId, long coachId, LocalDate startDate,
            LocalDate endDate) {
        assert startDate != null && endDate != null : "the dates cannot be null";

        return runner.query(connection, SQL_FIND_OVERLAPPING, rows(), facilityId, coachId, endDate.toString(),
                startDate.toString());
    }

    /**
     * Returns every course that runs some day between two dates, without its days
     * of the week.
     *
     * @param connection open transaction connection.
     * @param from       first day, included.
     * @param to         last day, included.
     * @return the courses, by the time of their sessions.
     */
    @SneakyThrows
    public List<Course> findBetween(Connection connection, LocalDate from, LocalDate to) {
        assert from != null && to != null : "the dates cannot be null";

        return runner.query(connection, SQL_FIND_BETWEEN, rows(), to.toString(), from.toString());
    }

    /** Finds the courses an employee gives or gave, the latest first, without their weekdays. */
    @SneakyThrows
    public List<Course> findOfCoach(Connection connection, long coachId) {
        return runner.query(connection, SQL_FIND_OF_COACH, rows(), coachId);
    }

    private static ResultSetHandler<List<Course>> rows() {
        return result -> {
            List<Course> courses = new ArrayList<>();
            while (result.next())
                courses.add(map(result));
            return courses;
        };
    }

    private static Course map(ResultSet row) throws SQLException {
        Course course = new Course();
        course.setId(row.getLong("id"));
        course.setVersion(row.getInt("version"));
        course.setName(row.getString("name"));
        course.setMonthlyFeeCents(row.getLong("monthlyFeeCents"));
        course.setStartDate(LocalDate.parse(row.getString("startDate")));
        course.setEndDate(LocalDate.parse(row.getString("endDate")));
        course.setFacilityId(row.getLong("facilityId"));
        course.setCoachId(row.getLong("coachId"));
        course.setSessionStart(LocalTime.parse(row.getString("sessionStart")));
        course.setSessionHours(row.getInt("sessionHours"));
        course.setCapacity(row.getInt("capacity"));
        course.setQuorum(row.getInt("quorum"));
        return course;
    }
}
