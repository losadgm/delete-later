package ips103.app.persistence;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.time.LocalDate;

import ips103.app.domain.entity.CourseEnrollment;
import ips103.app.domain.entity.CourseWaitingEntry;

import ips103.app.domain.value.MemberCourse;
import ips103.app.domain.value.EnrolledCourse;
import ips103.app.domain.value.Period;

/**
 * Access to the enrollments of the members in the courses.
 */
public interface Enrollments {

    /** Creates an active episode, assigning its ID and initial version. */
    void create(CourseEnrollment enrollment);

    /** Current uncancelled episode, if any. */
    Optional<CourseEnrollment> findActive(long memberId, long courseId);

    /**
     * Returns the uncancelled episodes of a member, in every course.
     *
     * @param memberId member enrolled.
     * @return the episodes, oldest ID first, empty if there are none.
     */
    List<CourseEnrollment> findActiveOf(long memberId);

    /** All episodes of a member/course pair, oldest ID first. */
    List<CourseEnrollment> findHistory(long memberId, long courseId);

    /** Number of uncancelled episodes occupying places in a course. */
    int countActive(long courseId);

    /**
     * Cancels an active episode with optimistic locking. Returns false when it
     * is missing, already cancelled, or its version changed. History is retained.
     */
    boolean cancel(long enrollmentId, int version, LocalDate cancelledOn);

    /** Appends a queue entry, assigning its persistent FIFO ID. */
    void addWaiting(CourseWaitingEntry entry);

    /** Current queue entry for a member/course pair. */
    Optional<CourseWaitingEntry> findWaiting(long memberId, long courseId);

    /**
     * Returns the queue entries of a member, in every course.
     *
     * @param memberId member waiting.
     * @return the entries, oldest ID first, empty if there are none.
     */
    List<CourseWaitingEntry> findWaitingOf(long memberId);

    /** Queue entries of a course in ascending persistent ID order. */
    List<CourseWaitingEntry> listWaiting(long courseId);

    /** One-based position, empty when the member is not waiting. */
    OptionalInt waitingPosition(long memberId, long courseId);

    /** Removes a queue entry; false if another operation already removed it. */
    boolean removeWaiting(long entryId);

    /**
     * Returns one fee per member/course with a common date between the period,
     * course dates and an enrollment episode (inclusive cancellation date).
     * Multiple episodes in the period do not duplicate the fee. Waiting is free.
     *
     * @param period period to charge.
     * @return the courses to pay, ordered by member and course name, empty if
     *         there are none.
     */
    List<EnrolledCourse> findToPay(Period period);

    /**
     * Returns every course a member is or was enrolled in.
     *
     * @param memberId member enrolled.
     * @return the courses, the latest to start first, empty if there are none.
     */
    List<MemberCourse> findOfMember(long memberId);
}
