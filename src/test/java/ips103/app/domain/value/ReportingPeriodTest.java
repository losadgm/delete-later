package ips103.app.domain.value;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import ips103.app.domain.value.ReportingPeriod.Kind;

class ReportingPeriodTest {
    /** A Wednesday. */
    private static final LocalDate DAY = LocalDate.of(2026, 11, 25);

    @Test
    void aWeekRunsFromMondayToSunday() {
        ReportingPeriod week = ReportingPeriod.containing(Kind.WEEK, DAY);

        assertEquals(new Period(LocalDate.of(2026, 11, 23), LocalDate.of(2026, 11, 29)), week.days());
        assertEquals(7, week.length());
    }

    @Test
    void aMonthAndAYearAreWhole() {
        assertEquals(new Period(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)),
                ReportingPeriod.containing(Kind.MONTH, DAY).days());
        assertEquals(new Period(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)),
                ReportingPeriod.containing(Kind.YEAR, DAY).days());
    }

    @Test
    void theOneBeforeIsTheWeekTheMonthOrTheYearBefore() {
        assertEquals(ReportingPeriod.containing(Kind.WEEK, DAY.minusWeeks(1)),
                ReportingPeriod.containing(Kind.WEEK, DAY).previous());
        assertEquals(new Period(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31)),
                ReportingPeriod.containing(Kind.MONTH, DAY).previous().days(), "a whole month, whatever its length");
        assertEquals(new Period(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31)),
                ReportingPeriod.containing(Kind.YEAR, DAY).previous().days());
    }

    @Test
    void theRangeBeforeHasTheSameDaysAndEndsTheDayBeforeItStarts() {
        ReportingPeriod tenDays = ReportingPeriod.between(LocalDate.of(2026, 11, 11), LocalDate.of(2026, 11, 20));

        assertEquals(ReportingPeriod.between(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 10)),
                tenDays.previous());
        assertEquals(ReportingPeriod.between(LocalDate.of(2026, 11, 21), LocalDate.of(2026, 11, 30)),
                tenDays.next());
    }

    @Test
    void theOneAfterIsOfTheSameKind() {
        assertEquals(ReportingPeriod.containing(Kind.MONTH, LocalDate.of(2026, 12, 1)),
                ReportingPeriod.containing(Kind.MONTH, DAY).next());
        assertEquals(ReportingPeriod.containing(Kind.MONTH, DAY),
                ReportingPeriod.containing(Kind.MONTH, DAY).next().previous());
    }
}
