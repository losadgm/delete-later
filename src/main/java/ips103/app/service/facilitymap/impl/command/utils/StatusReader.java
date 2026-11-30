package ips103.app.service.facilitymap.impl.command.utils;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.validation.ValidationError;
import ips103.app.domain.validation.booking.BookingPolicy;
import ips103.app.domain.validation.booking.Stretch;
import ips103.app.domain.value.FacilityOccupancy;
import ips103.app.service.booking.BookingService.FacilityDay;
import ips103.app.service.booking.BookingService.HourSlot;
import ips103.app.service.booking.BookingService.Reason;
import ips103.app.service.facilitymap.FacilityMapService.FacilityStatus;

/**
 * Turns the day of each facility, as the timeline of bookings reads it, into how
 * the facility is now and whether it can be booked today. Being open is about the
 * hour under way; being bookable, about the hours still to come.
 */
public final class StatusReader {

    private StatusReader() {
    }

    /**
     * Reads the status of every facility from its day.
     *
     * @param today the day of each facility, read for today.
     * @param now   the time of the club.
     * @return the status of each facility, in the same order.
     */
    public static List<FacilityStatus> statusesOf(List<FacilityDay> today, LocalDateTime now) {
        assert today != null && now != null : "the days and the time are needed";
        LocalDateTime hour = now.truncatedTo(ChronoUnit.HOURS);
        List<String> closedReasons = BookingPolicy.SLOT_TIME.check(new Stretch(hour, hour.plus(BookingPolicy.HOUR)))
                .errors().stream().map(ValidationError::code).distinct().toList();
        boolean open = closedReasons.isEmpty();
        return today.stream().map(day -> statusOf(day, now, hour, open, closedReasons)).toList();
    }

    private static FacilityStatus statusOf(FacilityDay day, LocalDateTime now, LocalDateTime hour, boolean open,
            List<String> closedReasons) {
        Optional<HourSlot> underWay = open ? day.hourAt(hour) : Optional.empty();
        LocalDateTime first = BookingPolicy.firstStart(now);
        List<HourSlot> toCome = day.hours().stream().filter(slot -> !slot.start().isBefore(first)).toList();
        Optional<LocalDateTime> bookableFrom = toCome.stream().filter(HourSlot::isFree).map(HourSlot::start)
                .findFirst();
        return new FacilityStatus(day.facility().getId(), day.facility().getCode(), day.facility().getName(),
                day.facility().getType(), day.facility().knownCapacity(), BookingPolicy.OPENS, BookingPolicy.CLOSES,
                open, closedReasons, underWay.map(slot -> occupancyOf(day, slot)).orElse(FacilityOccupancy.CLOSED),
                underWay.map(HourSlot::placesTaken).orElse(0L), BookingPolicy.STAFFED.holds(day.facility()),
                bookableFrom, bookableFrom.isPresent() ? List.of() : reasonsOf(day, toCome));
    }

    /** How busy an hour is: held by a group, empty, full or shared. */
    private static FacilityOccupancy occupancyOf(FacilityDay day, HourSlot slot) {
        if (slot.heldByAGroup())
            return FacilityOccupancy.GROUP;
        if (slot.placesTaken() == 0)
            return FacilityOccupancy.FREE;
        return day.placesLeft(slot).filter(left -> left == 0).isPresent() ? FacilityOccupancy.FULL
                : FacilityOccupancy.SHARED;
    }

    /**
     * Why no hour of today can be booked: what stops the whole day, or what stops
     * the first hour still to come, or that the club has no hour left today.
     */
    private static List<String> reasonsOf(FacilityDay day, List<HourSlot> toCome) {
        if (!day.dayReasons().isEmpty())
            return codes(day.dayReasons());
        return toCome.stream().findFirst().map(slot -> codes(slot.asFirst()))
                .orElse(List.of("booking.time.closed"));
    }

    private static List<String> codes(List<Reason> reasons) {
        return reasons.stream().map(Reason::code).distinct().toList();
    }
}
