package ips103.app.domain.validation;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.stream.Collectors;

import ips103.app.domain.entity.Course;
import ips103.app.domain.validation.booking.BookingPolicy;

/**
 * Business rules of a course that need nothing but its own data: what it must
 * have, its dates, its days, the time of its sessions and its quorum.
 */
public final class CoursePolicy {
    /** The fewest hours a session of a course lasts. */
    public static final int MIN_SESSION_HOURS = 1;
    /** The most hours a session of a course lasts. */
    public static final int MAX_SESSION_HOURS = 2;

    private CoursePolicy() {
    }

    /**
     * Checks every rule of a course that needs nothing but the course.
     *
     * @param course course to check.
     * @return the broken rules, empty if the course is valid.
     */
    public static ValidationResult validate(Course course) {
        assert course != null : "the course cannot be null";

        ValidationResult result = ValidationResult.valid();
        if (course.getName().isBlank())
            result.add("name", "course.name.required");
        if (course.getMonthlyFeeCents() <= 0)
            result.add("monthlyFeeCents", "course.fee.required");
        if (course.getFacilityId() <= 0)
            result.add("facilityId", "course.facility.required");
        if (course.getCoachId() <= 0)
            result.add("coachId", "course.coach.required");

        ValidationResult dates = validateDates(course.getStartDate(), course.getEndDate());
        ValidationResult days = validateDays(course.getDays());
        result.addAll(dates);
        result.addAll(days);
        if (dates.isValid() && days.isValid()
                && !everyDayFallsBetween(course.getDays(), course.getStartDate(), course.getEndDate()))
            result.add("days", "course.days.outOfDates");

        result.addAll(validateSession(course.getSessionStart(), course.getSessionHours()));

        if (course.getCapacity() < 1)
            result.add("capacity", "course.capacity.required");
        else if (course.getQuorum() >= course.getCapacity())
            result.add("quorum", "course.quorum.belowCapacity");
        return result;
    }

    /**
     * Checks the dates of a course: both are required and the course cannot end
     * before it starts. A course can start and end on the same day.
     *
     * @param startDate first day of the course, {@code null} if not chosen.
     * @param endDate   last day of the course, {@code null} if not chosen.
     * @return the broken rules, empty if the dates are valid.
     */
    public static ValidationResult validateDates(LocalDate startDate, LocalDate endDate) {
        ValidationResult result = ValidationResult.valid();
        if (startDate == null)
            result.add("startDate", "course.startDate.required");
        if (endDate == null)
            result.add("endDate", "course.endDate.required");
        if (startDate != null && endDate != null && endDate.isBefore(startDate))
            result.add("endDate", "course.endDate.beforeStart");
        return result;
    }

    /**
     * Checks that a course does not start in the past: it can start today only
     * when its sessions start later than the current time.
     *
     * <p>
     * A missing date or time is not reported here: the other rules do it.
     *
     * @param startDate    first day of the course, {@code null} if not chosen.
     * @param sessionStart when every session starts, {@code null} if not chosen.
     * @param now          the current date and time.
     * @return the broken rules, empty if the course starts in time.
     */
    public static ValidationResult validateStart(LocalDate startDate, LocalTime sessionStart,
            LocalDateTime now) {
        assert now != null : "the current moment cannot be null";

        ValidationResult result = ValidationResult.valid();
        if (startDate == null)
            return result;
        if (startDate.isBefore(now.toLocalDate()))
            result.add("startDate", "course.startDate.past");
        else if (startDate.equals(now.toLocalDate()) && sessionStart != null
                && !sessionStart.isAfter(now.toLocalTime()))
            result.add("sessionStart", "course.sessionStart.past");
        return result;
    }

    /**
     * Checks the days of the week of a course: at least one, and only days the
     * club opens.
     *
     * @param days days of every week the course has a session.
     * @return the broken rules, empty if the days are valid.
     */
    public static ValidationResult validateDays(Set<DayOfWeek> days) {
        ValidationResult result = ValidationResult.valid();
        if (days == null || days.isEmpty())
            return result.add("days", "course.days.required");
        if (!BookingPolicy.OPEN_DAYS.containsAll(days))
            result.add("days", "course.days.closed");
        return result;
    }

    /**
     * Checks the time of a session: it starts on the hour, lasts 1 or 2 hours and
     * falls within the opening hours of the club.
     *
     * @param startTime when the session starts, {@code null} if not chosen.
     * @param hours     how many hours the session lasts.
     * @return the broken rules, empty if the session is valid.
     */
    public static ValidationResult validateSession(LocalTime startTime, int hours) {
        ValidationResult result = ValidationResult.valid();
        if (startTime == null)
            result.add("sessionStart", "course.sessionStart.required");
        else if (!startTime.equals(startTime.truncatedTo(ChronoUnit.HOURS)))
            result.add("sessionStart", "course.sessionStart.onTheHour");
        if (hours < MIN_SESSION_HOURS || hours > MAX_SESSION_HOURS)
            result.add("sessionHours", "course.sessionHours.range");
        if (result.isValid() && (startTime.isBefore(BookingPolicy.OPENS)
                || startTime.isAfter(BookingPolicy.CLOSES.minusHours(hours))))
            result.add("sessionStart", "course.sessionStart.closed");
        return result;
    }

    /**
     * Tells whether every chosen day of the week happens at least once between
     * two dates.
     *
     * @param days      days of the week chosen.
     * @param startDate first day, included.
     * @param endDate   last day, included.
     * @return {@code true} if each day falls at least once between the dates.
     */
    static boolean everyDayFallsBetween(Set<DayOfWeek> days, LocalDate startDate, LocalDate endDate) {
        // The first seven days of the range already hold every day of the week it has.
        Set<DayOfWeek> inRange = startDate.datesUntil(endDate.plusDays(1)).limit(7)
                .map(LocalDate::getDayOfWeek).collect(Collectors.toSet());
        return inRange.containsAll(days);
    }
}