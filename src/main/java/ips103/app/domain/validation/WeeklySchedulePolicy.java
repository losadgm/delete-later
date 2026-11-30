package ips103.app.domain.validation;

import java.time.DayOfWeek;
import java.util.List;

import ips103.app.domain.entity.Schedule;
import ips103.app.domain.entity.WorkPeriod;
import ips103.app.domain.value.WorkdayType;

/**
 * Business rules that relate a weekly schedule with its work periods.
 */
public final class WeeklySchedulePolicy {
    /** Days worked per week (out of the 6 possible, Monday to Saturday). */
    public static final int WORKED_DAYS = 5;

    private WeeklySchedulePolicy() {
    }

    /**
     * Validates the schedule attributes and its work periods.
     *
     * @param schedule schedule to validate, with its work periods.
     * @return the broken rules, empty if the weekly schedule is valid.
     */
    public static ValidationResult validate(Schedule schedule) {
        assert schedule != null : "schedule cannot be null";
        List<WorkPeriod> periods = schedule.getPeriods();
        assert periods != null : "the periods of the schedule cannot be null";
        assert periods.stream().filter(p -> p == null).count() == 0 : "periods cannot contain null";

        ValidationResult result = schedule.validate();

        if (periods.isEmpty())
            return result.add("periods", "schedule.periods.required");

        if (periods.size() != WORKED_DAYS)
            result.add("periods", "schedule.workedDays.count");

        if (periods.stream().anyMatch(period -> period.getDay() == DayOfWeek.SUNDAY))
            result.add("periods", "schedule.days.sunday");

        if (periods.stream().map(WorkPeriod::getDay).distinct().count() != periods.size())
            result.add("periods", "schedule.days.repeated");

        WorkdayType workdayType = schedule.getWorkdayType();
        for (int i = 0; i < periods.size(); i++) {
            WorkPeriod period = periods.get(i);
            ValidationResult periodValidation = period.validate();
            result.addAll(periodValidation, "periods[" + i + "]");
            if (workdayType != null && periodValidation.isValid()
                    && period.durationHours() != workdayType.hoursPerDay())
                result.add("periods[" + i + "]", "schedule.hours.perDay");
        }
        return result;
    }
}
