package ips103.app.persistence.sql.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.List;

import org.apache.commons.dbutils.QueryRunner;
import org.apache.commons.dbutils.handlers.ColumnListHandler;
import org.apache.commons.dbutils.handlers.ScalarHandler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.Course;
import ips103.app.persistence.sql.impl.utils.Database;

/**
 * Integration tests of the courses against the database.
 */
class SqlCoursesTest {
    private final QueryRunner runner = new QueryRunner();
    private Connection connection;
    private SqlCourses courses;

    @BeforeEach
    void createTheDatabase() {
        Database database = new Database();
        database.createDatabase();
        database.loadData();
        connection = database.getConnection();
        courses = new SqlCourses(connection);
    }

    @AfterEach
    void closeTheConnection() throws Exception {
        if (connection != null)
            connection.close();
    }

    @Test
    void givesTheSavedCourseItsIdAndItsFirstVersion() throws SQLException {
        Course course = course();

        courses.create(course);

        assertTrue(course.getId() > 0);
        assertEquals(1, course.getVersion());
    }

    @Test
    void savesTheDaysOfTheCourse() throws SQLException {
        Course course = course();

        courses.create(course);

        List<String> days = runner.query(connection, "SELECT day FROM CourseDays WHERE courseId = ? ORDER BY day",
                new ColumnListHandler<String>(), course.getId());
        assertEquals(List.of("MONDAY", "WEDNESDAY"), days);
    }

    @Test
    void savesTheStartOfTheSessionsAsHoursAndMinutes() throws SQLException {
        Course course = course();

        courses.create(course);

        assertEquals("09:00", runner.query(connection, "SELECT sessionStart FROM Courses WHERE id = ?",
                new ScalarHandler<String>(), course.getId()));
    }

    @Test
    void knowsTheNameOfASavedCourseWhateverTheCase() throws SQLException {
        courses.create(course());

        assertTrue(courses.nameExists("Yoga"));
        assertTrue(courses.nameExists("YOGA"));
    }

    @Test
    void doesNotKnowANameNoCourseHas() throws SQLException {
        courses.create(course());

        assertFalse(courses.nameExists("Zumba"));
    }

    private Course course() throws SQLException {
        long facilityId = runner.query(connection, "SELECT id FROM Facilities WHERE code = 'gym'",
                new ScalarHandler<Number>()).longValue();
        long coachId = runner.query(connection, "SELECT id FROM Employees ORDER BY id LIMIT 1",
                new ScalarHandler<Number>()).longValue();

        Course course = new Course();
        course.setName("Yoga");
        course.setMonthlyFeeCents(2800);
        course.setFacilityId(facilityId);
        course.setCoachId(coachId);
        course.setStartDate(LocalDate.of(2026, 12, 1));
        course.setEndDate(LocalDate.of(2027, 3, 1));
        course.setDays(EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY));
        course.setSessionStart(LocalTime.of(9, 0));
        course.setSessionHours(1);
        course.setCapacity(10);
        course.setQuorum(3);
        return course;
    }
}