package ips103.app.service.course.impl;

import java.time.Clock;
import java.util.List;
import java.util.Objects;

import ips103.app.domain.value.MemberCourseSummary;
import ips103.app.service.CommandExecutor;
import ips103.app.service.course.CourseEnrollmentService;
import ips103.app.service.course.impl.command.JoinCourseWaitingList;
import ips103.app.service.course.impl.command.ListMemberCourses;
import ips103.app.service.course.impl.command.QuitCourse;
import ips103.app.service.course.impl.command.SignUpForCourse;
import ips103.app.service.exceptions.BusinessException;

/** Member course use cases executed through the application's guarded executor. */
public final class CourseEnrollmentServiceImpl implements CourseEnrollmentService {
    private final CommandExecutor commands;
    private final Clock clock;

    public CourseEnrollmentServiceImpl(CommandExecutor commands, Clock clock) {
        this.commands = Objects.requireNonNull(commands);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override public List<MemberCourseSummary> listAvailable(long memberId) throws BusinessException {
        return commands.execute(new ListMemberCourses(memberId, clock));
    }

    @Override public MemberCourseSummary signUp(long memberId, long courseId) throws BusinessException {
        return commands.execute(new SignUpForCourse(memberId, courseId, clock));
    }

    @Override public MemberCourseSummary joinWaitingList(long memberId, long courseId) throws BusinessException {
        return commands.execute(new JoinCourseWaitingList(memberId, courseId, clock));
    }

    @Override public MemberCourseSummary quit(long memberId, long courseId) throws BusinessException {
        return commands.execute(new QuitCourse(memberId, courseId, clock));
    }
}
