package ips103.app.service.booking.impl.command.utils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import ips103.app.domain.entity.Booking;
import ips103.app.domain.entity.BookingAttendee;
import ips103.app.domain.entity.BookingSlot;
import ips103.app.domain.validation.booking.BookingPolicy;
import ips103.app.domain.validation.booking.Stretch;
import ips103.app.domain.value.BookingKind;
import ips103.app.domain.value.BookingStatus;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;

/**
 * Builds a new booking and checks every rule it has to hold, without saving it or
 * spending any use: what booking does first, and what checking a booking does
 * alone.
 */
public final class NewBooking {

    private NewBooking() {
    }

    /**
     * Builds the booking and checks it.
     *
     * @param work        operations available during the command.
     * @param now         current date and time.
     * @param bookerId    member who books.
     * @param facilityId  facility to book.
     * @param kind        individual or group.
     * @param slots       its slots, each a stretch of whole hours.
     * @param attendeeIds everyone attending, the booker included.
     * @return the booking, not saved yet, with its attendees still without a pass.
     * @throws BusinessException with every broken rule, if any.
     */
    public static Booking checked(UnitOfWork work, LocalDateTime now, long bookerId,
            long facilityId, BookingKind kind, List<Stretch> slots, List<Long> attendeeIds)
            throws BusinessException {
        Booking booking = new Booking(0, 0, facilityId, bookerId, kind, BookingStatus.ACTIVE, now, now,
                new ArrayList<>(), new ArrayList<>());
        attendeeIds.forEach(id -> booking.getAttendees().add(new BookingAttendee(0, 0, 0, id, 0)));
        slots.forEach(slot -> booking.getSlots().add(new BookingSlot(0, 0, 0, slot.start(), slot.end())));
        BusinessChecks.check(BookingPolicy.TO_BOOK.check(BookingFactsReader.toBook(work, booking, now)));
        return booking;
    }
}
