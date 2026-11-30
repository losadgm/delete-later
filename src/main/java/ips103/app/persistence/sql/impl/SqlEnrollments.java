package ips103.app.persistence.sql.impl;

import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

import ips103.app.domain.entity.CourseEnrollment;
import ips103.app.domain.entity.CourseWaitingEntry;

import ips103.app.domain.value.MemberCourse;
import ips103.app.domain.value.EnrolledCourse;
import ips103.app.domain.value.Period;
import ips103.app.persistence.Enrollments;
import ips103.app.persistence.sql.impl.gateway.EnrollmentGateway;
import ips103.app.persistence.sql.impl.gateway.CourseWaitingGateway;

/**
 * Implementation of the {@link Enrollments} contract over the database.
 */
public final class SqlEnrollments implements Enrollments {
    private final Connection connection;
    private final EnrollmentGateway enrollments = new EnrollmentGateway();
    private final CourseWaitingGateway waiting = new CourseWaitingGateway();

    /**
     * Creates the repository bound to an open connection.
     *
     * @param connection open connection of the transaction in progress.
     */
    public SqlEnrollments(Connection connection) {
        assert connection != null : "connection cannot be null";
        this.connection = connection;
    }

    @Override public void create(CourseEnrollment enrollment) { enrollments.insert(connection, enrollment); }
    @Override public Optional<CourseEnrollment> findActive(long memberId, long courseId) {
        return enrollments.findActive(connection, memberId, courseId);
    }
    @Override public List<CourseEnrollment> findActiveOf(long memberId) {
        return enrollments.findActiveOf(connection, memberId);
    }
    @Override public List<CourseEnrollment> findHistory(long memberId, long courseId) {
        return enrollments.findHistory(connection, memberId, courseId);
    }
    @Override public int countActive(long courseId) { return enrollments.countActive(connection, courseId); }
    @Override public boolean cancel(long id, int version, LocalDate cancelledOn) {
        return enrollments.cancel(connection, id, version, cancelledOn);
    }
    @Override public void addWaiting(CourseWaitingEntry entry) { waiting.insert(connection, entry); }
    @Override public Optional<CourseWaitingEntry> findWaiting(long memberId, long courseId) {
        return waiting.find(connection, memberId, courseId);
    }
    @Override public List<CourseWaitingEntry> findWaitingOf(long memberId) {
        return waiting.findOf(connection, memberId);
    }
    @Override public List<CourseWaitingEntry> listWaiting(long courseId) { return waiting.list(connection, courseId); }
    @Override public OptionalInt waitingPosition(long memberId, long courseId) {
        return waiting.position(connection, memberId, courseId);
    }
    @Override public boolean removeWaiting(long entryId) { return waiting.delete(connection, entryId); }

    /** {@inheritDoc} */
    @Override
    public List<EnrolledCourse> findToPay(Period period) {
        return enrollments.findToPay(connection, period);
    }

    /** {@inheritDoc} */
    @Override
    public List<MemberCourse> findOfMember(long memberId) {
        return enrollments.findOfMember(connection, memberId);
    }
}
