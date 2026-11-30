package ips103.app.service.course.impl.command;

import static ips103.app.service.utils.BusinessChecks.check;

import java.time.Clock;
import java.time.LocalDate;

import ips103.app.domain.entity.CourseEnrollment;
import ips103.app.domain.value.MemberCourseSummary;
import ips103.app.persistence.UnitOfWork;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.service.WriteCommand;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;

/** Cancels an episode and promotes the first eligible waiting member atomically. */
@RequiresPermission(Permission.MANAGE_OWN_COURSE_ENROLLMENTS)
public record QuitCourse(long memberId, long courseId, Clock clock)
        implements WriteCommand<MemberCourseSummary>, RequiresSelf {
    @Override public Owner owner() { return Owner.fromMemberId(memberId); }

    @Override public MemberCourseSummary execute(UnitOfWork work) throws BusinessException {
        var member = EnrollmentSupport.member(work, memberId);
        var course = EnrollmentSupport.course(work, courseId);
        var enrollments = work.forEnrollments();
        check(enrollments.findWaiting(memberId, courseId).isEmpty(), "courseId", "courseEnrollment.waiting");
        var active = enrollments.findActive(memberId, courseId);
        if (active.isEmpty()) {
            check(!enrollments.findHistory(memberId, courseId).isEmpty(), "courseId", "courseEnrollment.notEnrolled");
            return EnrollmentSupport.summary(work, member, course);
        }
        var today = LocalDate.now(clock);
        var episode = active.orElseThrow();
        if (!enrollments.cancel(episode.getId(), episode.getVersion(), today))
            throw new PersistenceException("Enrollment changed during cancellation");
        if (!course.getEndDate().isBefore(today)) {
            for (var entry : enrollments.listWaiting(courseId)) {
                if (!enrollments.removeWaiting(entry.getId()))
                    throw new PersistenceException("Course queue changed during promotion");
                var candidate = work.forMembers().findById(entry.getMemberId());
                if (candidate.isEmpty() || !candidate.orElseThrow().isActive())
                    continue;
                enrollments.create(new CourseEnrollment(0, 0, entry.getMemberId(), courseId, today, null));
                break;
            }
        }
        return EnrollmentSupport.summary(work, member, course);
    }
}
