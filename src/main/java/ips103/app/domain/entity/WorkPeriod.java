package ips103.app.domain.entity;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;

import ips103.app.domain.validation.ValidationResult;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

/**
 * Continuous work stretch on a given day (split shifts are not allowed).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class WorkPeriod {
    /** Earliest time at which a work period can start. */
    public static final LocalTime EARLIEST_TIME = LocalTime.of(8, 0);
    /** Latest time at which a work period can end. */
    public static final LocalTime LATEST_TIME = LocalTime.of(20, 0);

    private long id;
    /** Version for optimistic locking. */
    private int version;
    private long scheduleId;
    @NonNull
    private DayOfWeek day;
    @NonNull
    private LocalTime start;
    @NonNull
    private LocalTime end;

    /**
     * Returns whether the stretch covers a moment: its day, from its start
     * included to its end excluded.
     *
     * @param moment the moment to check.
     * @return whether the employee works at that moment by this stretch.
     */
    public boolean covers(LocalDateTime moment) {
        assert moment != null : "the moment cannot be null";
        LocalTime time = moment.toLocalTime();
        return moment.getDayOfWeek() == day && !time.isBefore(start) && time.isBefore(end);
    }

    /** Duration of the stretch in hours. */
    public long durationHours() {
        return Duration.between(start, end).toHours();
    }

    /**
     * @param from start of the range.
     * @param to   end of the range.
     * @return whether this period covers the whole range (both ends included).
     */
    public boolean covers(LocalTime from, LocalTime to) {
        assert from != null && to != null : "the range cannot be null";
        return !from.isBefore(start) && !to.isAfter(end);
    }

    /**
     * Validates the work period business rules.
     *
     * @return the broken rules, empty if the period is valid. The properties are
     *         relative to the period.
     */
    public ValidationResult validate() {
        ValidationResult result = ValidationResult.valid();
        if (day == null)
            result.add("day", "workPeriod.day.required");
        if (start == null || end == null) {
            result.add("start", "workPeriod.time.required");
            return result;
        }
        if (!start.isBefore(end))
            result.add("end", "workPeriod.time.order");
        if (start.isBefore(EARLIEST_TIME))
            result.add("start", "workPeriod.time.tooEarly");
        if (end.isAfter(LATEST_TIME))
            result.add("end", "workPeriod.time.tooLate");
        return result;
    }
}
