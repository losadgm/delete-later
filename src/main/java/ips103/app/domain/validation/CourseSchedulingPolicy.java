package ips103.app.domain.validation;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import ips103.app.domain.entity.Course;
import ips103.app.domain.entity.Schedule;

/**
 * Business rules of a course against the rest of the timetable of the club: the
 * schedule of its coach, the other courses of its coach and the other courses of
 * its facility.
 */
public final class CourseSchedulingPolicy {
    private static final int MINUTES_PER_HOUR = 60;

    private CourseSchedulingPolicy() {
    }

    /**
     * Checks that the coach works, by the weekly schedule, the whole of every
     * session of the course.
     *
     * @param course   course to check, with valid days and session.
     * @param schedule weekly schedule of the coach.
     * @return the broken rules, empty if the coach works every session.
     */
    public static ValidationResult validateCoachSchedule(Course course, Schedule schedule) {
        assert course != null : "the course cannot be null";
        assert schedule != null : "the schedule cannot be null";

        LocalTime start = course.getSessionStart();
        LocalTime end = start.plusHours(course.getSessionHours());
        boolean works = course.getDays().stream().allMatch(day -> schedule.periodOn(day)
                .map(period -> period.covers(start, end)).orElse(false));

        ValidationResult result = ValidationResult.valid();
        if (!works)
            result.add("coachId", "course.coach.notWorking");
        return result;
    }

    /**
     * Checks that the coach does not give another course at the same time: a day
     * both courses have a session, their sessions overlap. One session can start
     * when the other ends.
     *
     * @param course course to check, with valid dates, days and session.
     * @param others other courses that may clash with it.
     * @return the broken rules, empty if the coach is free.
     */
    public static ValidationResult validateCoachCourses(Course course, List<Course> others) {
        ValidationResult result = ValidationResult.valid();
        if (isCoachBusy(course, course.getCoachId(), others))
            result.add("coachId", "course.coach.busy");
        return result;
    }

    /**
     * Tells whether a coach gives another course at the time of the sessions of a
     * course: a day both courses have a session, their sessions overlap.
     *
     * @param course  course whose sessions are checked, with valid dates, days and
     *                session.
     * @param coachId id of the coach.
     * @param others  other courses that may clash with it.
     * @return {@code true} if the coach is busy.
     */
    public static boolean isCoachBusy(Course course, long coachId, List<Course> others) {
        assert course != null : "the course cannot be null";
        assert others != null : "the other courses cannot be null";

        return others.stream()
                .filter(other -> other.getId() != course.getId() && other.getCoachId() == coachId)
                .anyMatch(other -> closerThan(course, other, 0) && meetOnTheSameDay(course, other));
    }

    /**
     * Checks that the facility has room for the course and the courses of the
     * facility that are next to it. Two courses are next to each other when, a
     * day both have a session, their sessions overlap or one starts less than the
     * margin after the other ends. They can only be so when the facility holds
     * the members of all of them that are there at the same time.
     *
     * @param course           course to check, with valid dates, days and session.
     * @param others           other courses that may clash with it.
     * @param facilityCapacity capacity of the facility of the course.
     * @param marginHours      hours that must go by between two courses.
     * @return the broken rules, empty if the facility has room.
     */
    public static ValidationResult validateFacilitySpace(Course course, List<Course> others, int facilityCapacity,
            int marginHours) {
        ValidationResult result = ValidationResult.valid();
        if (course.getCapacity() > freePlaces(course, others, facilityCapacity, marginHours))
            result.add("facilityId", "course.facility.full");
        return result;
    }

    /**
     * Counts the places the facility has left for the course: its capacity minus
     * the members of the courses next to it that are there at the same time, at
     * the busiest moment of any of its sessions.
     *
     * @param course           course to place, with valid dates, days and session;
     *                         its own capacity does not matter.
     * @param others           other courses that may clash with it.
     * @param facilityCapacity capacity of the facility of the course.
     * @param marginHours      hours that must go by between two courses.
     * @return the free places, never below zero.
     */
    public static int freePlaces(Course course, List<Course> others, int facilityCapacity, int marginHours) {
        assert course != null : "the course cannot be null";
        assert others != null : "the other courses cannot be null";
        assert marginHours >= 0 : "the margin cannot be negative: " + marginHours;

        int margin = marginHours * MINUTES_PER_HOUR;
        List<Course> neighbours = others.stream()
                .filter(other -> other.getId() != course.getId() && other.getFacilityId() == course.getFacilityId())
                .filter(other -> closerThan(course, other, margin) && meetOnTheSameDay(course, other))
                .toList();
        if (neighbours.isEmpty())
            return Math.max(0, facilityCapacity);

        int free = facilityCapacity;
        for (LocalDate date : sessionDates(course)) {
            List<Course> thatDay = neighbours.stream().filter(neighbour -> meetsOn(neighbour, date)).toList();
            for (int moment : busiestMoments(course, thatDay)) {
                int taken = thatDay.stream()
                        .filter(neighbour -> start(neighbour) <= moment && moment < end(neighbour) + margin)
                        .mapToInt(Course::getCapacity).sum();
                free = Math.min(free, facilityCapacity - taken);
            }
        }
        return Math.max(0, free);
    }

    /**
     * The moments the facility can hold the most members along with the course:
     * when it starts and when a neighbour starts after it.
     */
    private static List<Integer> busiestMoments(Course course, List<Course> neighbours) {
        List<Integer> moments = new ArrayList<>();
        moments.add(start(course));
        neighbours.stream().map(CourseSchedulingPolicy::start).filter(start -> start > start(course))
                .forEach(moments::add);
        return moments;
    }

    /**
     * Tells whether the sessions of two courses overlap, or one starts less than a
     * margin after the other ends.
     *
     * @param a             a course.
     * @param b             another course.
     * @param marginMinutes minutes that must go by between them.
     * @return {@code true} if they are closer than the margin.
     */
    static boolean closerThan(Course a, Course b, int marginMinutes) {
        return start(a) < end(b) + marginMinutes && start(b) < end(a) + marginMinutes;
    }

    /**
     * Tells whether two courses have a session on some same date.
     *
     * @param a a course.
     * @param b another course.
     * @return {@code true} if some date both have a session.
     */
    static boolean meetOnTheSameDay(Course a, Course b) {
        LocalDate first = a.getStartDate().isAfter(b.getStartDate()) ? a.getStartDate() : b.getStartDate();
        LocalDate last = a.getEndDate().isBefore(b.getEndDate()) ? a.getEndDate() : b.getEndDate();
        if (first.isAfter(last))
            return false;
        // The first seven days of the range already hold every day of the week it has.
        return first.datesUntil(last.plusDays(1)).limit(7)
                .anyMatch(date -> a.getDays().contains(date.getDayOfWeek())
                        && b.getDays().contains(date.getDayOfWeek()));
    }

    private static boolean meetsOn(Course course, LocalDate date) {
        return !date.isBefore(course.getStartDate()) && !date.isAfter(course.getEndDate())
                && course.getDays().contains(date.getDayOfWeek());
    }

    private static List<LocalDate> sessionDates(Course course) {
        return course.getStartDate().datesUntil(course.getEndDate().plusDays(1))
                .filter(date -> course.getDays().contains(date.getDayOfWeek())).toList();
    }

    /** Minute of the day the session starts. */
    private static int start(Course course) {
        return course.getSessionStart().toSecondOfDay() / 60;
    }

    /** Minute of the day the session ends. */
    private static int end(Course course) {
        return start(course) + course.getSessionHours() * MINUTES_PER_HOUR;
    }
}