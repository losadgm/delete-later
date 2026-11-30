package ips103.app.persistence.sql.impl.gateway;

import java.sql.Connection;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.CourseEnrollment;
import ips103.app.persistence.exceptions.PersistenceException;

import lombok.SneakyThrows;
import org.apache.commons.dbutils.QueryRunner;
import org.apache.commons.dbutils.handlers.MapListHandler;
import org.apache.commons.dbutils.handlers.ScalarHandler;
import org.apache.commons.dbutils.ResultSetHandler;

import ips103.app.domain.value.MemberCourse;
import ips103.app.domain.value.EnrolledCourse;
import ips103.app.domain.value.Period;
import ips103.app.persistence.sql.impl.utils.SqlQueries;

/**
 * Table Data Gateway of the {@code Enrollments} table, read together with the
 * {@code Courses} it points at.
 */
public class EnrollmentGateway {
    private static final String SQL_FIND_TO_PAY = SqlQueries.get("enrollment.findToPay");
    private static final String SQL_FIND_OF_MEMBER = SqlQueries.get("enrollment.findOfMember");

    private final QueryRunner runner = new QueryRunner();

    /** Inserts an active episode, assigning its generated identity. */
    @SneakyThrows
    public void insert(Connection connection, CourseEnrollment enrollment) {
        if (enrollment.getCancelledOn() != null)
            throw new IllegalArgumentException("A new enrollment must be active");
        Number id = runner.insert(connection, SqlQueries.get("enrollment.insert"), new ScalarHandler<Number>(),
                enrollment.getMemberId(), enrollment.getCourseId(), enrollment.getEnrolledOn().toString());
        if (id == null) throw new PersistenceException("No ID generated for enrollment");
        enrollment.setId(id.longValue());
        enrollment.setVersion(1);
    }

    /** Finds the current active episode. */
    @SneakyThrows
    public Optional<CourseEnrollment> findActive(Connection connection, long memberId, long courseId) {
        return runner.query(connection, SqlQueries.get("enrollment.findActive"), rows(), memberId, courseId)
                .stream().findFirst();
    }

    /** Finds the active episodes of a member, in every course. */
    @SneakyThrows
    public List<CourseEnrollment> findActiveOf(Connection connection, long memberId) {
        return runner.query(connection, SqlQueries.get("enrollment.findActiveOf"), rows(), memberId);
    }

    /** Finds all episodes, including cancelled ones. */
    @SneakyThrows
    public List<CourseEnrollment> findHistory(Connection connection, long memberId, long courseId) {
        return runner.query(connection, SqlQueries.get("enrollment.findHistory"), rows(), memberId, courseId);
    }

    /** Counts places occupied by active episodes. */
    @SneakyThrows
    public int countActive(Connection connection, long courseId) {
        return runner.query(connection, SqlQueries.get("enrollment.countActive"), new ScalarHandler<Number>(),
                courseId).intValue();
    }

    /** Cancels only the active episode at the supplied version. */
    @SneakyThrows
    public boolean cancel(Connection connection, long id, int version, LocalDate cancelledOn) {
        return runner.update(connection, SqlQueries.get("enrollment.cancel"), cancelledOn.toString(), id, version) == 1;
    }

    private static ResultSetHandler<List<CourseEnrollment>> rows() {
        return result -> {
            List<CourseEnrollment> found = new ArrayList<>();
            while (result.next()) {
                String cancelled = result.getString("cancelledOn");
                found.add(new CourseEnrollment(result.getLong("id"), result.getInt("version"),
                        result.getLong("memberId"), result.getLong("courseId"),
                        LocalDate.parse(result.getString("enrolledOn")),
                        cancelled == null ? null : LocalDate.parse(cancelled)));
            }
            return found;
        };
    }

    /**
     * Finds the courses that have to be paid in a period.
     *
     * @param connection open transaction connection.
     * @param period     period to charge.
     * @return the courses to pay, ordered by member and course name, empty if
     *         there are none.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<EnrolledCourse> findToPay(Connection connection, Period period) {
        assert period != null : "period cannot be null";

        return runner.query(connection, SQL_FIND_TO_PAY, new MapListHandler(), period.start().toString(),
                period.end().toString()).stream()
                .map(row -> new EnrolledCourse(((Number) row.get("memberId")).longValue(),
                        (String) row.get("course"), ((Number) row.get("amountCents")).longValue()))
                .toList();
    }

    /**
     * Finds every course a member is or was enrolled in.
     *
     * @param connection open transaction connection.
     * @param memberId   member enrolled.
     * @return the courses, the latest to start first, empty if there are none.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<MemberCourse> findOfMember(Connection connection, long memberId) {
        assert memberId > 0 : "member id must be positive: " + memberId;

        return runner.query(connection, SQL_FIND_OF_MEMBER, new MapListHandler(), memberId).stream()
                .map(row -> new MemberCourse((String) row.get("course"),
                        LocalDate.parse((String) row.get("enrolledOn")),
                        Optional.ofNullable((String) row.get("cancelledOn")).map(LocalDate::parse),
                        LocalDate.parse((String) row.get("startDate")),
                        LocalDate.parse((String) row.get("endDate")),
                        ((Number) row.get("monthlyFeeCents")).longValue()))
                .toList();
    }
}
