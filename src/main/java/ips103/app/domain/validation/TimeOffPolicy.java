package ips103.app.domain.validation;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.LeaveRequest;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.entity.WorkPeriod;
import ips103.app.domain.value.LeaveRequestStatus;
import ips103.app.domain.value.LeaveRequestType;

/**
 * Business rules of a PTO request: requested days, overlap, yearly allowance
 * and team coverage.
 */
public final class TimeOffPolicy {
    private final LocalDate start;
    private final LocalDate end;
    private final Employee employee;
    private final Schedule schedule;
    private final List<LeaveRequest> requests;
    private final LeaveRequestType type;
    private final List<LocalDate> requestedDays;
    private final Map<Long, Schedule> teammates;
    private final Map<Long, Set<LocalDate>> absences;

    /**
     * Creates the policy of a PTO request.
     *
     * @param employee  employee asking for the days.
     * @param schedule  schedule of the employee.
     * @param requests  requests already made by the employee.
     * @param start     first day requested.
     * @param end       last day requested.
     * @param type      category whose annual allowance is checked.
     * @param teammates schedules of the rest of the team, by employee id.
     * @param absences  days already taken by each teammate, by employee id.
     */
    public TimeOffPolicy(Employee employee, Schedule schedule, List<LeaveRequest> requests,
            LocalDate start, LocalDate end, LeaveRequestType type, Map<Long, Schedule> teammates,
            Map<Long, Set<LocalDate>> absences) {
        assert employee != null : "the employee cannot be null";
        assert schedule != null : "the schedule cannot be null";
        assert requests != null : "the requests cannot be null";
        assert start != null && end != null : "the range cannot be null";
        assert teammates != null : "the teammate schedules cannot be null";
        assert absences != null : "the absences cannot be null";
        this.start = start;
        this.end = end;
        this.employee = employee;
        this.schedule = schedule;
        this.requests = requests;
        this.type = Objects.requireNonNull(type, "type cannot be null");
        this.requestedDays = workingDays(schedule, start, end);
        this.teammates = teammates;
        this.absences = absences;
    }

    /**
     * Validates the request against the PTO rules.
     *
     * @return the broken rules, empty if the request is valid.
     */
    public ValidationResult validate() {
        ValidationResult result = ValidationResult.valid();
        result.addAll(validateRequestedDays());
        result.addAll(validateOverlap());
        result.addAll(validateAllowance());
        result.addAll(new TimeOffCoveragePolicy(employee, schedule,
                start, end,
                teammates, absences).validate());
        return result;
    }

    /** @return the days of the requested range in which the employee works. */
    List<LocalDate> requestedDays() {
        return requestedDays;
    }

    /**
     * Returns the days of a range on which the schedule has a work period.
     *
     * @param schedule schedule of the employee.
     * @param start    first day of the range.
     * @param end      last day of the range.
     * @return the working days of the range, empty if the range has none.
     */
    static List<LocalDate> workingDays(Schedule schedule, LocalDate start, LocalDate end) {
        assert schedule != null : "schedule cannot be null";
        assert start != null && end != null : "the range cannot be null";
        Set<DayOfWeek> workDays = workDays(schedule);
        return start.datesUntil(end.plusDays(1))
                .filter(date -> workDays.contains(date.getDayOfWeek()))
                .toList();
    }

    /**
     * Returns the working days reserved by pending or approved requests of a category.
     *
     * @param requests requests of the employee.
     * @param schedule schedule of the employee.
     * @param year     year to inspect.
     * @param type     category to count.
     * @return the days taken in the year.
     */
    public static int usedDays(List<LeaveRequest> requests, Schedule schedule, int year, LeaveRequestType type) {
        assert requests != null : "the requests cannot be null";
        Objects.requireNonNull(type, "type cannot be null");
        Set<DayOfWeek> workDays = workDays(schedule);
        return (int) requests.stream()
                .filter(request -> request.getType() == type)
                .filter(request -> request.getStatus() != LeaveRequestStatus.DENIED)
                .flatMap(request -> request.getStartDate().datesUntil(request.getEndDate().plusDays(1)))
                .filter(date -> date.getYear() == year && workDays.contains(date.getDayOfWeek()))
                .distinct()
                .count();
    }

    private ValidationResult validateRequestedDays() {
        ValidationResult result = ValidationResult.valid();
        return requestedDays.isEmpty() ? result.add("days", "timeOff.days.empty") : result;
    }

    private ValidationResult validateOverlap() {
        boolean overlaps = requests.stream()
                .filter(request -> request.getStatus() != LeaveRequestStatus.DENIED)
                .anyMatch(request -> requestedDays.stream().anyMatch(
                        date -> !date.isBefore(request.getStartDate()) && !date.isAfter(request.getEndDate())));
        ValidationResult result = ValidationResult.valid();
        return overlaps ? result.add("days", "timeOff.overlap") : result;
    }

    private ValidationResult validateAllowance() {
        Map<Integer, Long> requestedByYear = requestedDays.stream()
                .collect(Collectors.groupingBy(LocalDate::getYear, Collectors.counting()));
        boolean exceeds = requestedByYear.entrySet().stream()
                .anyMatch(entry -> usedDays(requests, schedule, entry.getKey(), type) + entry.getValue()
                        > type.daysPerYear());
        ValidationResult result = ValidationResult.valid();
        return exceeds ? result.add("days", "timeOff.allowance.exceeded") : result;
    }

    private static Set<DayOfWeek> workDays(Schedule schedule) {
        assert schedule != null : "schedule cannot be null";
        return schedule.getPeriods().stream().map(WorkPeriod::getDay).collect(Collectors.toSet());
    }

}
