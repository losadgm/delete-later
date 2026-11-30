package ips103.app.service.course.impl;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Course;
import ips103.app.domain.entity.Employee;
import ips103.app.service.CommandExecutor;
import ips103.app.service.course.CourseService;
import ips103.app.service.course.impl.command.CreateCourse;
import ips103.app.service.course.impl.command.FindAvailableCoaches;
import ips103.app.service.course.impl.command.FindFreePlaces;
import ips103.app.service.course.impl.command.ListCourses;
import ips103.app.service.exceptions.BusinessException;

/**
 * Service of the courses of the club.
 */
public final class CourseServiceImpl implements CourseService {
    private final CommandExecutor commands;
    private final Clock clock;
    private final int marginHours;

    /**
     * Creates the service.
     *
     * @param commands    executor that runs the commands.
     * @param clock       clock that gives the current date and time.
     * @param marginHours hours that must go by, the same day, between two courses
     *                    of a facility that does not hold both.
     */
    public CourseServiceImpl(CommandExecutor commands, Clock clock, int marginHours) {
        assert commands != null : "the executor cannot be null";
        assert clock != null : "the clock cannot be null";
        assert marginHours >= 0 : "the margin cannot be negative: " + marginHours;

        this.commands = commands;
        this.clock = clock;
        this.marginHours = marginHours;
    }

    /** {@inheritDoc} */
    @Override
    public Course create(Course course) throws BusinessException {
        return commands.execute(new CreateCourse(course, clock, marginHours));
    }

    /** {@inheritDoc} */
    @Override
    public List<Course> listBetween(LocalDate from, LocalDate to) throws BusinessException {
        return commands.execute(new ListCourses(from, to));
    }

    /** {@inheritDoc} */
    @Override
    public Optional<FreePlaces> freePlaces(Course course) throws BusinessException {
        return commands.execute(new FindFreePlaces(course, marginHours));
    }

    /** {@inheritDoc} */
    @Override
    public Optional<List<Employee>> availableCoaches(Course course) throws BusinessException {
        return commands.execute(new FindAvailableCoaches(course));
    }
}