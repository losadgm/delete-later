package ips103.app.service.dashboard.impl.command.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.LongStream;

import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.Booking;
import ips103.app.domain.entity.BookingAttendee;
import ips103.app.domain.entity.BookingSlot;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.Member;
import ips103.app.domain.value.BookingKind;
import ips103.app.domain.value.BookingStatus;
import ips103.app.domain.value.FacilityType;
import ips103.app.domain.value.MemberCategory;
import ips103.app.domain.value.Period;
import ips103.app.service.dashboard.ClubDashboardService.FacilityUse;
import ips103.app.service.dashboard.ClubDashboardService.MemberUsage;

class UseReportTest {
    /** A Monday: the club opens twelve hours a day, from Monday to Saturday. */
    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 2);
    private static final Period ONE_DAY = new Period(MONDAY, MONDAY);
    private static final LocalDateTime TEN = MONDAY.atTime(10, 0);

    @Test
    void countsTheOpenHoursOfTheOpenDaysOnly() {
        assertEquals(12, UseReport.openHoursIn(ONE_DAY));
        assertEquals(72, UseReport.openHoursIn(new Period(MONDAY, MONDAY.plusDays(6))), "Sunday is closed");
        assertEquals(0, UseReport.openHoursIn(new Period(MONDAY.plusDays(6), MONDAY.plusDays(6))));
    }

    @Test
    void measuresAFacilityByItsWorkingHoursBookedWhateverItsPlaces() {
        Facility gym = facility(10);
        List<Booking> bookings = List.of(booking(BookingKind.INDIVIDUAL, 1, slot(TEN, 2)),
                booking(BookingKind.GROUP, 4, slot(TEN.plusHours(4), 1)));

        FacilityUse use = UseReport.ofFacility(gym, bookings, ONE_DAY);

        assertEquals(3, use.bookedHours(), "two hours of one person and one hour of a group of four");
        assertEquals(12, use.openHours());
        assertEquals(3.0 / 12, use.rate(), 1e-9);
    }

    @Test
    void halfTheWorkingHoursBookedIsHalfTheFacility() {
        assertEquals(0.5, new FacilityUse(1, "Gym", FacilityType.GYM, 30, 60).rate(), 1e-9);
    }

    @Test
    void countsAnHourBookedMoreThanOnceOnce() {
        Facility hall = facility(null);
        List<Booking> bookings = List.of(booking(BookingKind.INDIVIDUAL, 1, slot(TEN, 1)),
                booking(BookingKind.INDIVIDUAL, 1, slot(TEN, 1)), booking(BookingKind.INDIVIDUAL, 1,
                        slot(TEN.plusHours(1), 1), slot(TEN.plusHours(5), 2)));

        FacilityUse use = UseReport.ofFacility(hall, bookings, ONE_DAY);

        assertEquals(4, use.bookedHours(), "an hour booked twice counts once");
        assertEquals(4.0 / 12, use.rate(), 1e-9);
    }

    @Test
    void neverMeasuresMoreThanTheWholeFacility() {
        assertEquals(1, new FacilityUse(1, "Gym", FacilityType.GYM, 13, 12).rate());
    }

    @Test
    void aFacilityKeepsItsType() {
        assertEquals(FacilityType.GYM, UseReport.ofFacility(facility(10), List.of(), ONE_DAY).type());
    }

    @Test
    void aRangeWhenTheClubIsClosedHasNoUse() {
        Period sunday = new Period(MONDAY.plusDays(6), MONDAY.plusDays(6));

        assertEquals(0, UseReport.ofFacility(facility(10), List.of(), sunday).rate());
    }

    @Test
    void sharesTheUsesSpentAmongTheActiveMembers() {
        List<Booking> bookings = List.of(booking(BookingKind.GROUP, 3, slot(TEN, 1)),
                booking(BookingKind.INDIVIDUAL, 1, slot(TEN, 2)));

        MemberUsage usage = UseReport.ofMembers(bookings, List.of(member(true), member(true), member(false)));

        assertEquals(4, usage.usesSpent(), "one use per attendee, whatever the hours");
        assertEquals(2, usage.activeMembers());
        assertEquals(2.0, usage.usesPerMember(), 1e-9);
    }

    @Test
    void aClubWithoutMembersHasNoUsePerMember() {
        assertEquals(0, UseReport.ofMembers(List.of(), List.of()).usesPerMember());
    }

    private static Facility facility(Integer capacity) {
        return new Facility(1, 1, "Gym", 1L, capacity, "gym", FacilityType.GYM);
    }

    private static BookingSlot slot(LocalDateTime start, int hours) {
        return new BookingSlot(0, 0, 0, start, start.plusHours(hours));
    }

    private static Booking booking(BookingKind kind, int attendees, BookingSlot... slots) {
        List<BookingAttendee> people = new ArrayList<>(LongStream.rangeClosed(1, attendees)
                .mapToObj(id -> new BookingAttendee(0, 0, 0, id, 0)).toList());
        return new Booking(0, 0, 1, 1, kind, BookingStatus.ACTIVE, TEN, TEN, people,
                new ArrayList<>(List.of(slots)));
    }

    private static Member member(boolean active) {
        return new Member(0, 0, 0, 0, "12345678Z", "Ana", "Lopez", "ana@example.com", "Street 1", "", active, MemberCategory.STANDARD, false);
    }
}
