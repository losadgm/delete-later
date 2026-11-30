package ips103.app.service.course.impl.command;

import static ips103.app.service.utils.BusinessChecks.check;

import java.time.Clock;
import java.time.LocalDate;

import ips103.app.domain.entity.CourseEnrollment;
import ips103.app.domain.value.MemberCourseSummary;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.WriteCommand;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;

/** Claims a free place without bypassing an existing queue. */
@RequiresPermission(Permission.MANAGE_OWN_COURSE_ENROLLMENTS)
public record SignUpForCourse(long memberId, long courseId, Clock clock)
        implements WriteCommand<MemberCourseSummary>, RequiresSelf {
    @Override public Owner owner() { return Owner.fromMemberId(memberId); }

    @Override public MemberCourseSummary execute(UnitOfWork work) throws BusinessException {
        var member = EnrollmentSupport.member(work, memberId);
        var course = EnrollmentSupport.course(work, courseId);
        var enrollments = work.forEnrollments();
        if (enrollments.findActive(memberId, courseId).isPresent())
            return EnrollmentSupport.summary(work, member, course);
        var today = LocalDate.now(clock);
        EnrollmentSupport.eligible(member, course, today);
        check(enrollments.listWaiting(courseId).isEmpty(), "courseId", "courseEnrollment.waiting");
        check(enrollments.countActive(courseId) < course.getCapacity(), "courseId", "courseEnrollment.course.full");
        enrollments.create(new CourseEnrollment(0, 0, memberId, courseId, today, null));
        return EnrollmentSupport.summary(work, member, course);
    }
}
