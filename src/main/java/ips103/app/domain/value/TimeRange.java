package ips103.app.domain.value;

import java.time.LocalDate;
import java.time.LocalTime;

import ips103.app.domain.validation.ValidationResult;

/**
 * A stretch of time inside one day, such as the one the administrator checks.
 *
 * @param day  the day.
 * @param from start of the range.
 * @param to   end of the range, later than the start.
 */
public record TimeRange(LocalDate day, LocalTime from, LocalTime to) {

    /** @return the broken rules, empty if the range is valid. */
    public ValidationResult validate() {
        ValidationResult result = ValidationResult.valid();
        if (day == null || from == null || to == null)
            result.add("range", "timeRange.required");
        else if (!from.isBefore(to))
            result.add("to", "timeRange.order");
        return result;
    }
}