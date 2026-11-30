package ips103.app.service.course.impl.command;

import static ips103.app.service.utils.BusinessChecks.check;

import java.time.Clock;
import java.time.LocalDate;

import ips103.app.domain.entity.CourseWaitingEntry;
import ips103.app.domain.value.MemberCourseSummary;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.WriteCommand;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;

/** Appends to a full course's persistent FIFO queue. */
@RequiresPermission(Permission.MANAGE_OWN_COURSE_ENROLLMENTS)
public record JoinCourseWaitingList(long memberId, long courseId, Clock clock)
        implements WriteCommand<MemberCourseSummary>, RequiresSelf {
    @Override public Owner owner() { return Owner.fromMemberId(memberId); }

    @Override public MemberCourseSummary execute(UnitOfWork work) throws BusinessException {
        var member = EnrollmentSupport.member(work, memberId);
        var course = EnrollmentSupport.course(work, courseId);
        var enrollments = work.forEnrollments();
        if (enrollments.findWaiting(memberId, courseId).isPresent())
            return EnrollmentSupport.summary(work, member, course);
        var today = LocalDate.now(clock);
        EnrollmentSupport.eligible(member, course, today);
        check(enrollments.findActive(memberId, courseId).isEmpty(), "courseId", "courseEnrollment.alreadyEnrolled");
        check(enrollments.countActive(courseId) >= course.getCapacity(), "courseId", "courseEnrollment.course.hasPlaces");
        enrollments.addWaiting(new CourseWaitingEntry(0, memberId, courseId, today));
        return EnrollmentSupport.summary(work, member, course);
    }
}
