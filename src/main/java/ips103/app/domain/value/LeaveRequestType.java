package ips103.app.domain.value;

/** Bureaucratic category of a time off request, independent of its duration. */
public enum LeaveRequestType {
    PERSONAL(10), VACATION(22);

    private final int daysPerYear;

    LeaveRequestType(int daysPerYear) {
        this.daysPerYear = daysPerYear;
    }

    /** @return the annual working-day allowance for this category. */
    public int daysPerYear() {
        return daysPerYear;
    }
}
