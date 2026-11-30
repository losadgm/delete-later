package ips103.app.service.booking.change.impl.command.utils;

import java.time.LocalDateTime;

import ips103.app.domain.entity.Booking;
import ips103.app.domain.validation.booking.BookingPolicy;
import ips103.app.domain.validation.booking.ChangeFacts;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.booking.impl.command.utils.BookingFactsReader;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;

/**
 * Reads a booking its booker wants to change, and checks it still can.
 */
public final class OwnBooking {

    private OwnBooking() {
    }

    /**
     * Returns the booking if the member made it, it was not changed since it was
     * read, and it can still change.
     *
     * @param work      operations available during the command.
     * @param memberId  member who wants to change it.
     * @param bookingId booking to change.
     * @param version   version that was read.
     * @param now       current date and time.
     * @return the booking.
     * @throws BusinessException with the rule it breaks.
     */
    public static Booking read(UnitOfWork work, long memberId, long bookingId, int version,
            LocalDateTime now) throws BusinessException {
        ChangeFacts facts = BookingFactsReader.toChange(work, bookingId, memberId, version, now);
        BusinessChecks.check(BookingPolicy.TO_CHANGE.check(facts));
        return facts.booking();
    }
}
