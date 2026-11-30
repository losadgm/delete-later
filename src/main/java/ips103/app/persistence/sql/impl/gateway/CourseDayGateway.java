package ips103.app.persistence.sql.impl.gateway;

import java.sql.Connection;
import java.time.DayOfWeek;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.apache.commons.dbutils.QueryRunner;
import org.apache.commons.dbutils.handlers.ColumnListHandler;

import ips103.app.persistence.sql.impl.utils.SqlQueries;
import lombok.SneakyThrows;

/**
 * Table Data Gateway of the {@code CourseDays} table.
 */
public class CourseDayGateway {
    private static final String SQL_INSERT = SqlQueries.get("courseDay.insert");
    private static final String SQL_FIND_BY_COURSE = SqlQueries.get("courseDay.findByCourse");

    private final QueryRunner runner = new QueryRunner();

    /**
     * Inserts a day of the week a course has a session.
     *
     * @param connection open transaction connection.
     * @param courseId   id of the course.
     * @param day        day of the week.
     */
    @SneakyThrows
    public void insert(Connection connection, long courseId, DayOfWeek day) {
        assert courseId > 0 : "course id must be positive: " + courseId;
        assert day != null : "the day cannot be null";

        runner.update(connection, SQL_INSERT, courseId, day.name());
    }

    /**
     * Returns the days of the week a course has a session.
     *
     * @param connection open transaction connection.
     * @param courseId   id of the course.
     * @return the days of the course.
     */
    @SneakyThrows
    public Set<DayOfWeek> findByCourse(Connection connection, long courseId) {
        assert courseId > 0 : "course id must be positive: " + courseId;

        List<String> names = runner.query(connection, SQL_FIND_BY_COURSE, new ColumnListHandler<String>(), courseId);
        Set<DayOfWeek> days = EnumSet.noneOf(DayOfWeek.class);
        names.forEach(name -> days.add(DayOfWeek.valueOf(name)));
        return days;
    }
}