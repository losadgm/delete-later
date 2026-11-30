package ips103.app.domain.validation;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.entity.WorkPeriod;

/** Checks every absent work period against the union of available teammate shifts. */
public final class TimeOffCoveragePolicy {
    private final Employee employee;
    private final Schedule schedule;
    private final List<LocalDate> requestedDays;
    private final Map<Long, Schedule> teammates;
    private final Map<Long, Set<LocalDate>> absences;

    public TimeOffCoveragePolicy(Employee employee, Schedule schedule, LocalDate start, LocalDate end,
            Map<Long, Schedule> teammates, Map<Long, Set<LocalDate>> absences) {
        this.employee = employee;
        this.schedule = schedule;
        this.requestedDays = TimeOffPolicy.workingDays(schedule, start, end);
        this.teammates = teammates;
        this.absences = absences;
    }

    public ValidationResult validate() {
        ValidationResult result = ValidationResult.valid();
        if (employee.getWorkTeamId() == null)
            return result.add("team", "timeOff.team.required");
        for (LocalDate date : requestedDays)
            for (WorkPeriod period : periodsOn(schedule, date.getDayOfWeek()))
                if (!isCovered(period, date))
                    return result.add("days", "timeOff.coverage.uncovered");
        return result;
    }

    private boolean isCovered(WorkPeriod absence, LocalDate date) {
        LocalTime coveredUntil = absence.getStart();
        for (WorkPeriod period : availablePeriods(absence.getDay(), date)) {
            if (period.getStart().isAfter(coveredUntil))
                break;
            if (period.getEnd().isAfter(coveredUntil))
                coveredUntil = period.getEnd();
            if (!coveredUntil.isBefore(absence.getEnd()))
                return true;
        }
        return false;
    }

    private List<WorkPeriod> availablePeriods(DayOfWeek day, LocalDate date) {
        return teammates.entrySet().stream()
                .filter(teammate -> !absences.getOrDefault(teammate.getKey(), Set.of()).contains(date))
                .flatMap(teammate -> periodsOn(teammate.getValue(), day).stream())
                .sorted(Comparator.comparing(WorkPeriod::getStart))
                .toList();
    }

    private static List<WorkPeriod> periodsOn(Schedule schedule, DayOfWeek day) {
        return schedule.getPeriods().stream().filter(period -> period.getDay() == day).toList();
    }
}
