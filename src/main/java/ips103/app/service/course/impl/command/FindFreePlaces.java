package ips103.app.service.course.impl.command;

import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Course;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.validation.CoursePolicy;
import ips103.app.domain.validation.CourseSchedulingPolicy;
import ips103.app.domain.validation.ValidationResult;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.course.CourseService.FreePlaces;

/**
 * Counts the places a facility has left for a course that is being written:
 * its capacity minus the courses that are there at the same time or closer than
 * the margin.
 */
@RequiresPermission(Permission.CREATE_COURSE)
public final class FindFreePlaces implements Command<Optional<FreePlaces>> {
    private final Course course;
    private final int marginHours;

    /**
     * Creates the command.
     *
     * @param course      course as written so far.
     * @param marginHours hours that must go by between two courses of a facility.
     */
    public FindFreePlaces(Course course, int marginHours) {
        assert course != null : "the course cannot be null";
        assert marginHours >= 0 : "the margin cannot be negative: " + marginHours;

        this.course = course;
        this.marginHours = marginHours;
    }

    /**
     * Counts the free places.
     *
     * @param work operations available during the command.
     * @return the free places and the capacity of the facility, empty while the
     *         course lacks valid dates, days, time or a facility with a capacity.
     */
    @Override
    public Optional<FreePlaces> execute(UnitOfWork work) {
        ValidationResult enough = CoursePolicy.validateDates(course.getStartDate(), course.getEndDate());
        enough.addAll(CoursePolicy.validateDays(course.getDays()));
        enough.addAll(CoursePolicy.validateSession(course.getSessionStart(), course.getSessionHours()));
        if (!enough.isValid())
            return Optional.empty();

        Optional<Integer> capacity = work.forFacilities().findById(course.getFacilityId())
                .flatMap(Facility::knownCapacity);
        if (capacity.isEmpty())
            return Optional.empty();

        List<Course> others = work.forCourses().findOverlapping(course.getFacilityId(), course.getCoachId(),
                course.getStartDate(), course.getEndDate());
        int free = CourseSchedulingPolicy.freePlaces(course, others, capacity.get(), marginHours);
        return Optional.of(new FreePlaces(free, capacity.get()));
    }
}