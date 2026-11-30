package ips103.app.presentation.swing.booking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.Facility;
import ips103.app.domain.value.FacilityType;
import ips103.app.service.booking.BookingService.FacilityDay;
import ips103.app.service.booking.BookingService.HourSlot;
import ips103.app.service.booking.BookingService.Reason;

/**
 * Unit tests of what an hour of a facility reads as, without any window.
 */
class AvailabilityTextsTest {

    private static final LocalDate DAY = LocalDate.of(2026, 11, 5);

    @Test
    void eachHourLooksLikeWhatABookingOfItFinds() {
        FacilityDay day = new FacilityDay(new Facility(1, 1, "Court", null, 4, "test", FacilityType.OTHER),
                DAY.atTime(8, 0), DAY.atTime(20, 0),
                hoursOf(DAY, List.of(
                        hour(8, List.of(reason("booking.time.past")), List.of(reason("booking.time.past"))),
                        new HourSlot(at(9), at(10), 2, false, false, List.of(), List.of()),
                        new HourSlot(at(10), at(11), 0, true, false, List.of(reason("booking.facility.taken")),
                                List.of(reason("booking.facility.taken"))),
                        hour(11, List.of(reason("booking.facility.full")), List.of(reason("booking.facility.full"))),
                        hour(12, List.of(reason("booking.facility.inUse")), List.of(reason("booking.facility.inUse"))),
                        new HourSlot(at(13), at(14), 1, false, true, List.of(reason("booking.attendee.tooClose")),
                                List.of()),
                        hour(14, List.of(reason("booking.attendee.tooClose")), List.of()))),
                List.of());
        FacilityDay alone = new FacilityDay(gym(), DAY.atTime(8, 0), DAY.atTime(20, 0),
                hoursOf(DAY, List.of(hour(8, List.of(reason("booking.attendee.tooClose")), List.of()))), List.of());

        assertEquals(AvailabilityTexts.Look.UNAVAILABLE, look(day, 8));
        assertEquals(AvailabilityTexts.Look.SHARED, look(day, 9), "two of four places taken");
        assertEquals(AvailabilityTexts.Look.GROUP, look(day, 10));
        assertEquals(AvailabilityTexts.Look.FULL, look(day, 11));
        assertEquals(AvailabilityTexts.Look.IN_USE, look(day, 12));
        assertEquals(AvailabilityTexts.Look.YOURS, look(day, 13), "the member's own booking reads as theirs");
        assertEquals(AvailabilityTexts.Look.ONLY_LATER, look(day, 14), "it can follow the free hour at 09:00");
        assertEquals(AvailabilityTexts.Look.FREE, look(day, 15));
        assertEquals(AvailabilityTexts.Look.TOO_CLOSE, look(alone, 8),
                "with no free hour before, it is just too close");
    }

    @Test
    void aFacilityNoTeamLooksAfterLooksUnstaffedAllDay() {
        FacilityDay day = new FacilityDay(gym(), DAY.atTime(8, 0), DAY.atTime(20, 0),
                hoursOf(DAY, List.of(hour(9, List.of(reason("booking.facility.unstaffed")),
                        List.of(reason("booking.facility.unstaffed"))))),
                List.of(reason("booking.facility.unstaffed")));

        assertEquals(AvailabilityTexts.Look.UNSTAFFED, look(day, 9));
        assertEquals(AvailabilityTexts.Look.UNSTAFFED, look(day, 15), "every hour of it");
    }

    @Test
    void aBookingStartsOnlyWhereAnHourIsFree() {
        FacilityDay day = new FacilityDay(gym(), DAY.atTime(8, 0), DAY.atTime(20, 0),
                hoursOf(DAY, List.of(
                        hour(9, List.of(reason("booking.facility.full")), List.of(reason("booking.facility.full"))),
                        hour(10, List.of(reason("booking.attendee.tooClose")), List.of()))),
                List.of());

        assertTrue(AvailabilityTexts.canStart(day, hourAt(day, 8)));
        assertFalse(AvailabilityTexts.canStart(day, hourAt(day, 9)));
        assertTrue(AvailabilityTexts.canStart(day, hourAt(day, 10)),
                "it cannot be the first, but it can follow an earlier one");
    }

    private static AvailabilityTexts.Look look(FacilityDay day, int hour) {
        return AvailabilityTexts.lookOf(day, hourAt(day, hour));
    }

    private static HourSlot hourAt(FacilityDay day, int hour) {
        return day.hourAt(at(hour)).orElseThrow();
    }

    private static FacilityDay day(List<HourSlot> special) {
        return new FacilityDay(gym(), DAY.atTime(8, 0), DAY.atTime(20, 0), hoursOf(DAY, special), List.of());
    }

    /** Every hour of a day, free but the ones given. */
    private static List<HourSlot> hoursOf(LocalDate date, List<HourSlot> special) {
        List<HourSlot> hours = new ArrayList<>();
        for (int hour = 8; hour < 20; hour++) {
            LocalDateTime start = date.atTime(hour, 0);
            hours.add(special.stream().filter(slot -> slot.start().equals(start)).findFirst()
                    .orElse(new HourSlot(start, start.plusHours(1), 0, false, false, List.of(), List.of())));
        }
        return hours;
    }

    private static HourSlot hour(int hour, List<Reason> asFirst, List<Reason> afterFirst) {
        return new HourSlot(at(hour), at(hour + 1), 0, false, false, asFirst, afterFirst);
    }

    private static Reason reason(String code) {
        return new Reason(code);
    }

    private static Facility gym() {
        return new Facility(1, 1, "Gym", null, null, "test", FacilityType.OTHER);
    }

    private static LocalDateTime at(int hour) {
        return DAY.atTime(hour, 0);
    }
}
