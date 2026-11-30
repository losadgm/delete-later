package ips103.app.service.course.impl.command;

import java.time.LocalDate;
import java.util.List;

import ips103.app.domain.entity.Course;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;

/**
 * Lists the courses that run some day between two dates, so the administrator
 * sees the timetable before creating a course.
 */
@RequiresPermission(Permission.CREATE_COURSE)
public final class ListCourses implements Command<List<Course>> {
    private final LocalDate from;
    private final LocalDate to;

    /**
     * Creates the command.
     *
     * @param from first day, included.
     * @param to   last day, included.
     */
    public ListCourses(LocalDate from, LocalDate to) {
        assert from != null && to != null : "the dates cannot be null";
        assert !to.isBefore(from) : "the range cannot end before it starts";

        this.from = from;
        this.to = to;
    }

    /** {@inheritDoc} */
    @Override
    public List<Course> execute(UnitOfWork work) {
        return work.forCourses().findBetween(from, to);
    }
}