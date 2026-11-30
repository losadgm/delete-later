package ips103.app.service.dashboard.impl.command.utils;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;

import ips103.app.domain.entity.Booking;
import ips103.app.domain.entity.BookingSlot;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.Member;
import ips103.app.domain.validation.booking.BookingPolicy;
import ips103.app.domain.value.Period;
import ips103.app.service.dashboard.ClubDashboardService.FacilityUse;
import ips103.app.service.dashboard.ClubDashboardService.MemberUsage;

/** Measures how much the facilities and the members used the club. */
public final class UseReport {

    private UseReport() {
    }

    /**
     * Measures the use of a facility over some days.
     *
     * @param facility the facility.
     * @param bookings its active bookings that start within the range.
     * @param range    the days measured.
     * @return its hours booked out of the hours the club was open.
     */
    public static FacilityUse ofFacility(Facility facility, List<Booking> bookings, Period range) {
        assert facility != null && bookings != null && range != null : "the facility, bookings and range are needed";
        int bookedHours = (int) bookings.stream().flatMap(booking -> hoursOf(booking.getSlots())).distinct().count();
        return new FacilityUse(facility.getId(), facility.getName(), facility.getType(), bookedHours,
                openHoursIn(range));
    }

    /**
     * Measures how much the members used the club.
     *
     * @param bookings the active bookings that start within the range.
     * @param members  every member of the club.
     * @return the uses the attendees spent and the members whose membership is in force.
     */
    public static MemberUsage ofMembers(List<Booking> bookings, List<Member> members) {
        assert bookings != null && members != null : "the bookings and the members are needed";
        int usesSpent = bookings.stream().mapToInt(booking -> booking.getAttendees().size()).sum();
        return new MemberUsage(usesSpent, (int) members.stream().filter(Member::isActive).count());
    }

    /**
     * Counts the hours the club opens within some days.
     *
     * @param range the days.
     * @return the open hours of its open days.
     */
    public static int openHoursIn(Period range) {
        assert range != null : "the range is needed";
        long openDays = range.start().datesUntil(range.end().plusDays(1)).filter(UseReport::isOpen).count();
        return (int) (openDays * Duration.between(BookingPolicy.OPENS, BookingPolicy.CLOSES).toHours());
    }

    private static boolean isOpen(LocalDate day) {
        return BookingPolicy.OPEN_DAYS.contains(day.getDayOfWeek());
    }

    /** The start of every hour the slots take. */
    private static Stream<LocalDateTime> hoursOf(List<BookingSlot> slots) {
        return slots.stream().flatMap(slot -> Stream.iterate(slot.getStart(), hour -> hour.isBefore(slot.getEnd()),
                hour -> hour.plus(BookingPolicy.HOUR)));
    }
}
