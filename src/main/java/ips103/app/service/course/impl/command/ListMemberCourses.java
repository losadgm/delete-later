package ips103.app.service.course.impl.command;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import ips103.app.domain.value.MemberCourseSummary;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;

/** Reads the catalog and own participation from a single transaction snapshot. */
@RequiresPermission(Permission.VIEW_MEMBER_COURSES)
public record ListMemberCourses(long memberId, Clock clock) implements Command<List<MemberCourseSummary>>, RequiresSelf {
    @Override public Owner owner() { return Owner.fromMemberId(memberId); }

    @Override public List<MemberCourseSummary> execute(UnitOfWork work) throws BusinessException {
        var member = EnrollmentSupport.member(work, memberId);
        return work.forCourses().findAvailable(LocalDate.now(clock)).stream()
                .map(course -> EnrollmentSupport.summary(work, member, course)).toList();
    }
}
