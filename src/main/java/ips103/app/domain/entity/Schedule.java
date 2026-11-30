package ips103.app.domain.entity;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.validation.ValidationResult;
import ips103.app.domain.value.AvailabilityStatus;
import ips103.app.domain.value.LeaveRequestStatus;
import ips103.app.domain.value.TimeRange;
import ips103.app.domain.value.WorkdayType;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

/**
 * Weekly schedule of an employee, with its work periods.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Schedule {
    private long id;
    private int version;
    @NonNull
    private WorkdayType workdayType;

    // --- Work periods of the aggregate ---

    private List<WorkPeriod> periods = new ArrayList<>();

    /**
     * Returns whether one of the periods covers a moment.
     *
     * @param moment the moment to check.
     * @return whether the schedule has the employee working at that moment.
     */
    public boolean worksAt(LocalDateTime moment) {
        assert moment != null : "the moment cannot be null";
        return periods.stream().anyMatch(period -> period.covers(moment));
    }

    /**
     * Copies the workday type and the work periods of another schedule onto this
     * one, keeping its identity and its version.
     *
     * @param other schedule to take the data from.
     */
    public void copyDataFrom(Schedule other) {
        assert other != null : "the other schedule cannot be null";
        this.workdayType = other.workdayType;
        this.periods = other.periods;
    }

    /**
     * Validates the schedule attributes.
     *
     * @return the broken rules, empty if the schedule is valid.
     */
    public ValidationResult validate() {
        ValidationResult result = ValidationResult.valid();
        if (workdayType == null)
            result.add("workdayType", "schedule.workdayType.required");
        return result;
    }

    /**
     * @param day day of the week.
     * @return the work period of that day, empty when the employee does not work it.
     */
    public Optional<WorkPeriod> periodOn(DayOfWeek day) {
        assert day != null : "the day cannot be null";
        return periods.stream().filter(period -> period.getDay() == day).findFirst();
    }

    /**
     * @param range    day and time range to check.
     * @param requests time off requests of the employee who follows this schedule.
     * @return on holiday if an approved request includes the day, working if the
     *         shift of that day covers the whole range, and not working otherwise.
     */
    public AvailabilityStatus statusAt(TimeRange range, List<LeaveRequest> requests) {
        assert range != null : "the range cannot be null";
        assert requests != null : "the requests cannot be null";

        // Only approved holidays count: a pending request leaves the employee available.
        boolean onHoliday = requests.stream()
                .filter(request -> request.getStatus() == LeaveRequestStatus.APPROVED)
                .anyMatch(request -> request.covers(range.day()));
        if (onHoliday)
            return AvailabilityStatus.ON_HOLIDAY;

        boolean working = periodOn(range.day().getDayOfWeek())
                .map(period -> period.covers(range.from(), range.to()))
                .orElse(false);
        return working ? AvailabilityStatus.WORKING : AvailabilityStatus.NOT_WORKING;
    }
}