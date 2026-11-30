package ips103.app.domain.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.Schedule;
import ips103.app.domain.entity.WorkPeriod;
import ips103.app.domain.value.WorkdayType;

/**
 * Unit tests of the team coverage rule.
 */
class WorkTeamCoveragePolicyTest {

    @Test
    void reportsMergedCoverageAndEveryGapWithoutCountingOverlapTwice() {
        var coverage = WorkTeamCoveragePolicy.coverage(List.of(
                schedule(LocalTime.of(14, 0), LocalTime.of(19, 0)),
                schedule(LocalTime.of(9, 0), LocalTime.of(12, 0)),
                schedule(LocalTime.of(10, 0), LocalTime.of(11, 0)),
                schedule(LocalTime.of(12, 0), LocalTime.of(13, 0))), DayOfWeek.MONDAY);
        assertEquals(List.of(
                new WorkTeamCoveragePolicy.Interval(LocalTime.of(9, 0), LocalTime.of(13, 0)),
                new WorkTeamCoveragePolicy.Interval(LocalTime.of(14, 0), LocalTime.of(19, 0))), coverage.covered());
        assertEquals(List.of(
                new WorkTeamCoveragePolicy.Interval(LocalTime.of(8, 0), LocalTime.of(9, 0)),
                new WorkTeamCoveragePolicy.Interval(LocalTime.of(13, 0), LocalTime.of(14, 0)),
                new WorkTeamCoveragePolicy.Interval(LocalTime.of(19, 0), LocalTime.of(20, 0))), coverage.gaps());
    }

    @Test
    void acceptsSequentialShiftsThatFillTheDay() {
        assertTrue(WorkTeamCoveragePolicy.validate(List.of(
                schedule(LocalTime.of(8, 0), LocalTime.of(12, 0)),
                schedule(LocalTime.of(12, 0), LocalTime.of(20, 0)))).isValid());
    }

    @Test
    void acceptsOverlappingShiftsThatStillFillTheDay() {
        assertTrue(WorkTeamCoveragePolicy.validate(List.of(
                schedule(LocalTime.of(8, 0), LocalTime.of(16, 0)),
                schedule(LocalTime.of(12, 0), LocalTime.of(20, 0)))).isValid());
    }

    @Test
    void rejectsADayWithAGap() {
        ValidationResult result = WorkTeamCoveragePolicy.validate(List.of(
                schedule(LocalTime.of(8, 0), LocalTime.of(12, 0)),
                schedule(LocalTime.of(14, 0), LocalTime.of(20, 0))));

        assertEquals(6, result.errors().size());
        assertTrue(result.errors().stream().allMatch(error -> error.property().equals("coverage")));
        assertTrue(result.errors().stream().anyMatch(error -> error.code().equals("workTeam.coverage.monday")));
    }

    @Test
    void rejectsADayThatStartsLateOrEndsEarly() {
        assertEquals(6, WorkTeamCoveragePolicy.validate(List.of(
                schedule(LocalTime.of(9, 0), LocalTime.of(20, 0)))).errors().size());
        assertEquals(6, WorkTeamCoveragePolicy.validate(List.of(
                schedule(LocalTime.of(8, 0), LocalTime.of(19, 0)))).errors().size());
    }

    @Test
    void ignoresAnInvalidShift() {
        ValidationResult result = WorkTeamCoveragePolicy.validate(List.of(
                schedule(LocalTime.of(8, 0), LocalTime.of(12, 0)),
                schedule(LocalTime.of(12, 0), LocalTime.of(12, 0))));

        assertEquals(6, result.errors().size());
    }

    @Test
    void rejectsAnEmptyTeam() {
        assertEquals(6, WorkTeamCoveragePolicy.validate(List.of()).errors().size());
    }

    private Schedule schedule(LocalTime start, LocalTime end) {
        Schedule schedule = new Schedule();
        schedule.setWorkdayType(WorkdayType.PART_TIME);
        schedule.setPeriods(new ArrayList<>());
        for (DayOfWeek day : DayOfWeek.values()) {
            if (day != DayOfWeek.SUNDAY) {
                WorkPeriod period = new WorkPeriod();
                period.setDay(day);
                period.setStart(start);
                period.setEnd(end);
                schedule.getPeriods().add(period);
            }
        }
        return schedule;
    }
}
