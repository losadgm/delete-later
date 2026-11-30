package ips103.app.domain.validation;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import ips103.app.domain.entity.Schedule;
import ips103.app.domain.entity.WorkPeriod;

/** A team must keep the opening window covered on every working day. */
public final class WorkTeamCoveragePolicy {
    private WorkTeamCoveragePolicy() {
    }

    /**
     * Validates that the schedules cover the opening window from Monday to
     * Saturday.
     *
     * @param schedules schedules of the team members.
     * @return the broken rules, empty if every working day is covered.
     */
    public static ValidationResult validate(List<Schedule> schedules) {
        assert schedules != null : "the schedules cannot be null";
        ValidationResult result = ValidationResult.valid();
        for (DayOfWeek day : DayOfWeek.values()) {
            if (day != DayOfWeek.SUNDAY && !coverage(schedules, day).gaps().isEmpty())
                result.add("coverage", "workTeam.coverage." + day.name().toLowerCase(Locale.ROOT));
        }
        return result;
    }

    /** A continuous interval in the team's weekly coverage. */
    public record Interval(LocalTime start, LocalTime end) { }

    /** Merged covered intervals and the gaps within the opening window. */
    public record DayCoverage(List<Interval> covered, List<Interval> gaps) {
        public DayCoverage {
            covered = List.copyOf(covered);
            gaps = List.copyOf(gaps);
        }
    }

    /** Calculates coverage using exactly the same valid periods as save validation. */
    public static DayCoverage coverage(List<Schedule> schedules, DayOfWeek day) {
        List<Interval> covered = new ArrayList<>();
        for (WorkPeriod period : periodsOn(schedules, day)) {
            if (covered.isEmpty() || period.getStart().isAfter(covered.get(covered.size() - 1).end())) {
                covered.add(new Interval(period.getStart(), period.getEnd()));
            } else {
                Interval previous = covered.get(covered.size() - 1);
                if (period.getEnd().isAfter(previous.end()))
                    covered.set(covered.size() - 1, new Interval(previous.start(), period.getEnd()));
            }
        }
        List<Interval> gaps = new ArrayList<>();
        LocalTime cursor = WorkPeriod.EARLIEST_TIME;
        for (Interval interval : covered) {
            if (interval.start().isAfter(cursor))
                gaps.add(new Interval(cursor, interval.start()));
            cursor = interval.end();
        }
        if (cursor.isBefore(WorkPeriod.LATEST_TIME))
            gaps.add(new Interval(cursor, WorkPeriod.LATEST_TIME));
        return new DayCoverage(covered, gaps);
    }

    private static List<WorkPeriod> periodsOn(List<Schedule> schedules, DayOfWeek day) {
        List<WorkPeriod> periods = new ArrayList<>();
        for (Schedule schedule : schedules)
            for (WorkPeriod period : schedule.getPeriods())
                if (period != null && period.getDay() == day && period.validate().isValid())
                    periods.add(period);
        periods.sort(Comparator.comparing(WorkPeriod::getStart));
        return periods;
    }
}
