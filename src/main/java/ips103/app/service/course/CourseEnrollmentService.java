package ips103.app.service.course;

import java.util.List;

import ips103.app.domain.value.MemberCourseSummary;
import ips103.app.service.exceptions.BusinessException;

/**
 * Member course use cases, separate from administrator course creation.
 *
 * <p>The caller captures memberId from the session. Every implementation must
 * verify it against the authenticated membership using the guarded executor and
 * RequiresSelf; an inherited staff permission does not establish membership.
 * Business-rule failures carry localized validation codes; technical failures use
 * the existing UnexpectedException convention. Implementations use an injected
 * Clock for dates, never a date supplied by the screen.
 *
 * <p>Each mutation rechecks stored state and returns the caller's committed
 * course snapshot. The controller then reloads the list. Concurrent requests must
 * not overbook or bypass existing waiting members. No operation implicitly
 * switches between signup and joining the waiting list.
 */
public interface CourseEnrollmentService {
    /**
     * Lists ongoing and upcoming courses (end date today or later), ordered by
     * start date, name, then ID. Includes full, enrolled and waiting courses.
     * Existing inactive members may read the list and their own state.
     *
     * @param memberId signed-in member whose participation is returned.
     * @return snapshots from one read transaction; empty if no courses remain.
     * @throws BusinessException if access is denied or the member does not exist.
     */
    List<MemberCourseSummary> listAvailable(long memberId) throws BusinessException;

    /**
     * Enrolls an active member in a course ending today or later, consuming one
     * free place. Repeating while already enrolled returns the current snapshot
     * without inserting another episode, even if eligibility has since changed.
     * Waiting members cannot bypass the queue.
     *
     * @param memberId signed-in member to enroll.
     * @param courseId course with a free place and no waiting members ahead.
     * @return enrolled course snapshot.
     * @throws BusinessException if access, membership, dates or availability fail.
     */
    MemberCourseSummary signUp(long memberId, long courseId) throws BusinessException;

    /**
     * Appends an active member to a full course's FIFO queue, provided its end
     * date has not passed. A repeated join preserves the original entry and returns
     * its current position, even if eligibility has since changed.
     * Enrolled members cannot join. If space is now available, the caller must
     * refresh and explicitly choose signup instead.
     *
     * @param memberId signed-in member to put in the queue.
     * @param courseId full course to wait for.
     * @return waiting course snapshot with a one-based position.
     * @throws BusinessException if access, membership, dates or course state fail.
     */
    MemberCourseSummary joinWaitingList(long memberId, long courseId) throws BusinessException;

    /**
     * Ends the member's active episode today without deleting billing history.
     * The cancellation month is charged in full, with at most one fee per member,
     * course and month even after rejoining. Inactive members may quit too.
     *
     * <p>In the same transaction, removes ineligible waiting entries until the
     * first active member is found and enrolls that member with today's date.
     * Missing or inactive memberships are ineligible. Ended courses do not promote
     * anyone. Without an eligible candidate the place remains free. Any failure
     * rolls back cancellation, skipped entries and promotion together.
     *
     * <p>A repeat after cancellation returns the current snapshot without another
     * promotion. A member with no enrollment history, or currently waiting, cannot
     * quit. No waiting-list withdrawal operation is exposed.
     *
     * @param memberId signed-in member whose enrollment ends.
     * @param courseId course to leave; it may already have ended.
     * @return course snapshot after cancellation, normally with participation NONE.
     * @throws BusinessException if access fails or there is no enrollment to quit.
     */
    MemberCourseSummary quit(long memberId, long courseId) throws BusinessException;
}
