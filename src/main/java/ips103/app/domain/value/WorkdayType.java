package ips103.app.domain.value;

/**
 * Type of workday of a schedule: full time (8 h/day) or part time (4 h/day).
 */
public enum WorkdayType {
    FULL_TIME(8),
    PART_TIME(4);

    private final int hoursPerDay;

    WorkdayType(int hoursPerDay) {
        this.hoursPerDay = hoursPerDay;
    }

    /** Hours worked each day with this workday type. */
    public int hoursPerDay() {
        return hoursPerDay;
    }
}
