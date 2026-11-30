package ips103.app.domain.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import ips103.app.domain.value.AvailabilityStatus;
import ips103.app.domain.value.LeaveRequestStatus;
import ips103.app.domain.value.LeaveRequestType;
import ips103.app.domain.value.TimeRange;
import ips103.app.domain.value.WorkdayType;

/**
 * Unit tests of the availability of an employee given by its schedule.
 */
class ScheduleTest {

    /** 20/10/2026 is a Tuesday. */
    private static final LocalDate TUESDAY = LocalDate.of(2026, 10, 20);

    @Test
    void isWorkingWhenTheShiftCoversTheWholeRange() {
        assertEquals(AvailabilityStatus.WORKING, schedule().statusAt(range(TUESDAY, 9, 12), List.of()));
    }

    @Test
    void isWorkingWhenTheRangeIsExactlyTheShift() {
        assertEquals(AvailabilityStatus.WORKING, schedule().statusAt(range(TUESDAY, 8, 16), List.of()));
    }

    @Test
    void isNotWorkingWhenTheRangeEndsAfterTheShift() {
        assertEquals(AvailabilityStatus.NOT_WORKING, schedule().statusAt(range(TUESDAY, 15, 17), List.of()));
    }

    @Test
    void isNotWorkingWhenTheRangeStartsBeforeTheShift() {
        assertEquals(AvailabilityStatus.NOT_WORKING, schedule().statusAt(range(TUESDAY, 7, 9), List.of()));
    }

    @Test
    void isNotWorkingOnADayWithoutShift() {
        assertEquals(AvailabilityStatus.NOT_WORKING,
                schedule().statusAt(range(TUESDAY.plusDays(1), 9, 12), List.of()));
    }

    @Test
    void isOnHolidayWhenAnApprovedRequestCoversTheDay() {
        assertEquals(AvailabilityStatus.ON_HOLIDAY,
                schedule().statusAt(range(TUESDAY, 9, 12), List.of(request(LeaveRequestStatus.APPROVED))));
    }

    @Test
    void isWorkingWhenTheRequestIsStillPending() {
        assertEquals(AvailabilityStatus.WORKING,
                schedule().statusAt(range(TUESDAY, 9, 12), List.of(request(LeaveRequestStatus.PENDING))));
    }

    @Test
    void ignoresDeniedRequests() {
        assertEquals(AvailabilityStatus.WORKING,
                schedule().statusAt(range(TUESDAY, 9, 12), List.of(request(LeaveRequestStatus.DENIED))));
    }

    /** Schedule that only works on Tuesdays, from 08:00 to 16:00. */
    private static Schedule schedule() {
        WorkPeriod tuesday = new WorkPeriod(0, 0, 1, DayOfWeek.TUESDAY, LocalTime.of(8, 0), LocalTime.of(16, 0));
        return new Schedule(1, 0, WorkdayType.FULL_TIME, List.of(tuesday));
    }

    private static TimeRange range(LocalDate day, int fromHour, int toHour) {
        return new TimeRange(day, LocalTime.of(fromHour, 0), LocalTime.of(toHour, 0));
    }

    /** Time off request from Monday to Wednesday around that Tuesday. */
    private static LeaveRequest request(LeaveRequestStatus status) {
        return new LeaveRequest(0, 0, 1, TUESDAY.minusDays(1), TUESDAY.plusDays(1), status, LeaveRequestType.VACATION);
    }
}