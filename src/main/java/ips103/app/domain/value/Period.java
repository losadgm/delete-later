package ips103.app.domain.value;

import java.time.LocalDate;
import java.time.YearMonth;

/**
 * Span of days, both included, that a set of receipts belongs to.
 *
 * @param start first day of the period.
 * @param end   last day of the period.
 */
public record Period(LocalDate start, LocalDate end) {

    /**
     * Creates the period.
     *
     * @throws IllegalArgumentException if a day is missing or the end is before
     *                                  the start.
     */
    public Period {
        if (start == null || end == null)
            throw new IllegalArgumentException("the period needs a start and an end");
        if (end.isBefore(start))
            throw new IllegalArgumentException("the end of the period cannot be before its start");
    }

    /**
     * Returns the period of a whole month.
     *
     * @param month month of the period.
     * @return the period from the first to the last day of the month.
     */
    public static Period ofMonth(YearMonth month) {
        assert month != null : "the month cannot be null";
        return new Period(month.atDay(1), month.atEndOfMonth());
    }
}