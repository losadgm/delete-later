package ips103.app.domain.value;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;

/**
 * The days a report measures: a whole week, a whole month, a whole year, or any
 * range between two days.
 *
 * @param kind how the days were chosen.
 * @param days the days measured, both ends included.
 */
public record ReportingPeriod(Kind kind, Period days) {

    /** How the days of a report are chosen. */
    public enum Kind {
        /** From Monday to Sunday. */
        WEEK,
        /** From the first to the last day of a month. */
        MONTH,
        /** From the first of January to the last of December. */
        YEAR,
        /** Any range between two days. */
        RANGE
    }

    /** Checks the period. */
    public ReportingPeriod {
        assert kind != null && days != null : "a period has a kind and its days";
    }

    /**
     * The whole week, month or year a day belongs to.
     *
     * @param kind WEEK, MONTH or YEAR.
     * @param day  any day of it.
     * @return the period.
     */
    public static ReportingPeriod containing(Kind kind, LocalDate day) {
        assert kind != null && kind != Kind.RANGE && day != null : "a week, a month or a year, and a day of it";
        return switch (kind) {
            case WEEK -> {
                LocalDate monday = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                yield new ReportingPeriod(kind, new Period(monday, monday.plusDays(6)));
            }
            case MONTH -> new ReportingPeriod(kind, Period.ofMonth(YearMonth.from(day)));
            default -> new ReportingPeriod(kind, new Period(day.withDayOfYear(1),
                    day.with(TemporalAdjusters.lastDayOfYear())));
        };
    }

    /**
     * The range between two days.
     *
     * @param from first day.
     * @param to   last day, not before the first.
     * @return the period.
     */
    public static ReportingPeriod between(LocalDate from, LocalDate to) {
        return new ReportingPeriod(Kind.RANGE, new Period(from, to));
    }

    /** @return the first day measured. */
    public LocalDate from() {
        return days.start();
    }

    /** @return the last day measured. */
    public LocalDate to() {
        return days.end();
    }

    /** @return how many days it measures. */
    public long length() {
        return ChronoUnit.DAYS.between(from(), to()) + 1;
    }

    /**
     * The period just before, of the same kind: the week, month or year before, or
     * the same number of days ending the day before a range starts.
     *
     * @return the period before.
     */
    public ReportingPeriod previous() {
        return kind == Kind.RANGE ? between(from().minusDays(length()), from().minusDays(1))
                : containing(kind, from().minusDays(1));
    }

    /**
     * The period just after, of the same kind.
     *
     * @return the period after.
     */
    public ReportingPeriod next() {
        return kind == Kind.RANGE ? between(to().plusDays(1), to().plusDays(length()))
                : containing(kind, to().plusDays(1));
    }
}
