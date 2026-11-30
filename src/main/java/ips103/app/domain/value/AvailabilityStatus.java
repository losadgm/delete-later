package ips103.app.domain.value;



/**
 * Where an employee is at a given moment.
 */
public enum AvailabilityStatus {
    /** Scheduled to work during the whole range. */
    WORKING,
    /** Not scheduled that day, or only during part of the range. */
    NOT_WORKING,
    /** On a time off request that includes the day. */
    ON_HOLIDAY
}
    

