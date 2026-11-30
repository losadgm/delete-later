package ips103.app.domain.value;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.OptionalInt;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MemberCourseSummaryTest {
    @Test
    void aCourseSnapshotCannotChangeWhenTheSourceScheduleChanges() {
        Set<DayOfWeek> days = EnumSet.of(DayOfWeek.MONDAY);
        MemberCourseSummary snapshot = summary(days, 2, CourseParticipation.NONE, OptionalInt.empty());

        days.add(DayOfWeek.FRIDAY);

        assertEquals(Set.of(DayOfWeek.MONDAY), snapshot.days());
        assertThrows(UnsupportedOperationException.class, () -> snapshot.days().add(DayOfWeek.FRIDAY));
    }

    @ParameterizedTest
    @CsvSource({"NONE,0", "ENROLLED,0", "WAITING,1", "WAITING,3"})
    void participationAndPositionDescribeTheMembersState(CourseParticipation state, int position) {
        OptionalInt waitingPosition = position == 0 ? OptionalInt.empty() : OptionalInt.of(position);
        MemberCourseSummary snapshot = summary(Set.of(DayOfWeek.MONDAY), 0, state, waitingPosition);

        assertEquals(state, snapshot.participation());
        assertEquals(waitingPosition, snapshot.waitingPosition());
    }

    @ParameterizedTest
    @CsvSource({"NONE,1", "ENROLLED,1", "WAITING,0", "WAITING,-1"})
    void impossibleWaitingStatesCannotReachTheView(CourseParticipation state, int position) {
        OptionalInt waitingPosition = position == 0 ? OptionalInt.empty() : OptionalInt.of(position);
        assertThrows(IllegalArgumentException.class,
                () -> summary(Set.of(DayOfWeek.MONDAY), 0, state, waitingPosition));
    }

    @ParameterizedTest
    @CsvSource({"-1", "5"})
    void invalidAvailabilityCannotBePresentedAsAValidCourse(int freePlaces) {
        assertThrows(IllegalArgumentException.class,
                () -> summary(Set.of(DayOfWeek.MONDAY), freePlaces, CourseParticipation.NONE, OptionalInt.empty()));
    }

    private static MemberCourseSummary summary(Set<DayOfWeek> days, int freePlaces,
            CourseParticipation state, OptionalInt position) {
        return new MemberCourseSummary(1, "Padel", 2, "Padel court", 3, "Coach",
                LocalDate.of(2026, 11, 1), LocalDate.of(2027, 6, 30), days, LocalTime.of(10, 0),
                1, 3500, 4, freePlaces, true, state, position);
    }
}
