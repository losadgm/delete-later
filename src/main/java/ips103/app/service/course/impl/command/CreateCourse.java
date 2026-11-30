package ips103.app.service.course.impl.command;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Booking;
import ips103.app.domain.entity.Course;
import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.validation.CoursePolicy;
import ips103.app.domain.validation.CourseSchedulingPolicy;
import ips103.app.domain.validation.ValidationResult;
import ips103.app.domain.value.BookingStatus;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;

/**
 * Creates a course after checking its own rules, what it needs from the rest of
 * the data (its facility, its coach and its name) and how it fits in the
 * timetable of the club. The bookings of the facility that share time with a
 * session of the course are cancelled: courses come before bookings.
 */
@RequiresPermission(Permission.CREATE_COURSE)
public final class CreateCourse implements Command<Course> {
    private final Course course;
    private final Clock clock;
    private final int marginHours;

    /**
     * Creates the command.
     *
     * @param course      course to create.
     * @param clock       clock that gives the current date and time.
     * @param marginHours hours that must go by between two courses of a facility.
     */
    public CreateCourse(Course course, Clock clock, int marginHours) {
        assert course != null : "the course cannot be null";
        assert clock != null : "the clock cannot be null";
        assert marginHours >= 0 : "the margin cannot be negative: " + marginHours;

        this.course = course;
        this.clock = clock;
        this.marginHours = marginHours;
    }

    /**
     * Checks the course, saves it and cancels the bookings it clashes with.
     *
     * @param work operations available during the command.
     * @return the saved course.
     * @throws BusinessException if the course breaks a rule.
     */
    @Override
    public Course execute(UnitOfWork work) throws BusinessException {
        LocalDateTime now = LocalDateTime.now(clock);
        ValidationResult validation = CoursePolicy.validate(course);
        validation.addAll(CoursePolicy.validateStart(course.getStartDate(), course.getSessionStart(), now));
        BusinessChecks.check(validation);

        Optional<Integer> facilityCapacity = checkFacility(work, validation);
        Optional<Employee> coach = checkCoach(work, validation);
        if (work.forCourses().nameExists(course.getName()))
            validation.add("name", "course.name.duplicated");
        BusinessChecks.check(validation);

        checkTimetable(work, validation, facilityCapacity.orElseThrow(), coach.orElseThrow());
        BusinessChecks.check(validation);

        work.forCourses().create(course);
        cancelClashingBookings(work, now);
        return course;
    }

    /** The facility exists, has a capacity set and holds the capacity of the course. */
    private Optional<Integer> checkFacility(UnitOfWork work, ValidationResult validation) {
        Optional<Facility> facility = work.forFacilities().findById(course.getFacilityId());
        if (facility.isEmpty()) {
            validation.add("facilityId", "course.facility.missing");
            return Optional.empty();
        }
        Optional<Integer> capacity = facility.get().knownCapacity();
        if (capacity.isEmpty())
            validation.add("facilityId", "course.facility.noCapacity");
        else if (course.getCapacity() > capacity.get())
            validation.add("capacity", "course.capacity.exceedsFacility");
        return capacity;
    }

    /** The coach is an employee of the system who is still active. */
    private Optional<Employee> checkCoach(UnitOfWork work, ValidationResult validation) {
        Optional<Employee> coach = work.forEmployees().findById(course.getCoachId());
        if (coach.isEmpty() || !coach.get().isActive()) {
            validation.add("coachId", "course.coach.unavailable");
            return Optional.empty();
        }
        return coach;
    }

    /**
     * The coach works every session and gives no other course at that time, and
     * the facility has room for the courses next to this one.
     */
    private void checkTimetable(UnitOfWork work, ValidationResult validation, int facilityCapacity,
            Employee coach) {
        Optional<Schedule> schedule = work.forSchedules().findById(coach.getScheduleId());
        if (schedule.isEmpty())
            validation.add("coachId", "course.coach.notWorking");
        else
            validation.addAll(CourseSchedulingPolicy.validateCoachSchedule(course, schedule.get()));

        List<Course> others = work.forCourses().findOverlapping(course.getFacilityId(), course.getCoachId(),
                course.getStartDate(), course.getEndDate());
        validation.addAll(CourseSchedulingPolicy.validateCoachCourses(course, others));
        validation.addAll(CourseSchedulingPolicy.validateFacilitySpace(course, others, facilityCapacity,
                marginHours));
    }

    /**
     * Cancels the active bookings of the facility that share time with a session
     * of the course, whatever room the facility has. Nothing is given back and
     * nobody is told.
     */
    private void cancelClashingBookings(UnitOfWork work, LocalDateTime now) {
        LocalTime start = course.getSessionStart();
        LocalTime end = start.plusHours(course.getSessionHours());
        course.getStartDate().datesUntil(course.getEndDate().plusDays(1))
                .filter(date -> course.getDays().contains(date.getDayOfWeek()))
                .forEach(date -> work.forBookings()
                        .findActiveOverlapping(course.getFacilityId(), date.atTime(start), date.atTime(end))
                        .forEach(booking -> cancel(work, booking, now)));
    }

    private static void cancel(UnitOfWork work, Booking booking, LocalDateTime now) {
        booking.setStatus(BookingStatus.CANCELLED);
        booking.setUpdatedAt(now);
        work.forBookings().update(booking);
    }
}