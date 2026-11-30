package ips103.app.service.course.impl.command;

import static ips103.app.service.utils.BusinessChecks.check;
import static ips103.app.service.utils.BusinessChecks.requirePresent;

import java.time.LocalDate;
import java.util.OptionalInt;

import ips103.app.domain.entity.Course;
import ips103.app.domain.entity.Member;
import ips103.app.domain.value.CourseParticipation;
import ips103.app.domain.value.MemberCourseSummary;
import ips103.app.persistence.UnitOfWork;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.service.exceptions.BusinessException;

/** Shared checks and snapshots, always evaluated inside the command transaction. */
final class EnrollmentSupport {
    private EnrollmentSupport() { }

    static Member member(UnitOfWork work, long memberId) throws BusinessException {
        return requirePresent(work.forMembers().findById(memberId), "memberId", "courseEnrollment.member.notFound");
    }

    static Course course(UnitOfWork work, long courseId) throws BusinessException {
        return requirePresent(work.forCourses().findById(courseId), "courseId", "courseEnrollment.course.notFound");
    }

    static void eligible(Member member, Course course, LocalDate today) throws BusinessException {
        check(member.isActive(), "memberId", "courseEnrollment.member.inactive");
        check(!course.getEndDate().isBefore(today), "courseId", "courseEnrollment.course.ended");
    }

    static MemberCourseSummary summary(UnitOfWork work, Member member, Course course) {
        var enrollments = work.forEnrollments();
        boolean active = enrollments.findActive(member.getId(), course.getId()).isPresent();
        OptionalInt position = enrollments.waitingPosition(member.getId(), course.getId());
        if (active && position.isPresent())
            throw new PersistenceException("A member cannot be both enrolled and waiting");
        CourseParticipation participation = active ? CourseParticipation.ENROLLED
                : position.isPresent() ? CourseParticipation.WAITING : CourseParticipation.NONE;
        var facility = work.forFacilities().findById(course.getFacilityId())
                .orElseThrow(() -> new PersistenceException("Course facility is missing"));
        var coach = work.forEmployees().findById(course.getCoachId())
                .orElseThrow(() -> new PersistenceException("Course coach is missing"));
        return new MemberCourseSummary(course.getId(), course.getName(), facility.getId(), facility.getName(),
                coach.getId(), coach.getName() + " " + coach.getSurname(), course.getStartDate(), course.getEndDate(),
                course.getDays(), course.getSessionStart(), course.getSessionHours(), course.getMonthlyFeeCents(),
                course.getCapacity(), course.getCapacity() - enrollments.countActive(course.getId()),
                member.isActive(), participation, position);
    }
}
