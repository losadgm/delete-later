package ips103.app.service.course.impl.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Course;
import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.validation.CoursePolicy;
import ips103.app.domain.validation.CourseSchedulingPolicy;
import ips103.app.domain.validation.ValidationResult;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;

/**
 * Finds the active employees who could give a course that is being written:
 * by their weekly schedule they work the whole of every session, and they give
 * no other course at that time.
 */
@RequiresPermission(Permission.CREATE_COURSE)
public final class FindAvailableCoaches implements Command<Optional<List<Employee>>> {
    private final Course course;

    /**
     * Creates the command.
     *
     * @param course course as written so far.
     */
    public FindAvailableCoaches(Course course) {
        assert course != null : "the course cannot be null";
        this.course = course;
    }

    /**
     * Finds the coaches.
     *
     * @param work operations available during the command.
     * @return the available employees by surname and name, empty while the course
     *         lacks valid dates, days or time.
     */
    @Override
    public Optional<List<Employee>> execute(UnitOfWork work) {
        ValidationResult enough = CoursePolicy.validateDates(course.getStartDate(), course.getEndDate());
        enough.addAll(CoursePolicy.validateDays(course.getDays()));
        enough.addAll(CoursePolicy.validateSession(course.getSessionStart(), course.getSessionHours()));
        if (!enough.isValid())
            return Optional.empty();

        List<Course> others = work.forCourses().findBetween(course.getStartDate(), course.getEndDate());
        List<Employee> available = new ArrayList<>();
        for (Employee employee : work.forEmployees().findActive()) {
            Optional<Schedule> schedule = work.forSchedules().findById(employee.getScheduleId());
            if (schedule.isPresent()
                    && CourseSchedulingPolicy.validateCoachSchedule(course, schedule.get()).isValid()
                    && !CourseSchedulingPolicy.isCoachBusy(course, employee.getId(), others))
                available.add(employee);
        }
        return Optional.of(available);
    }
}