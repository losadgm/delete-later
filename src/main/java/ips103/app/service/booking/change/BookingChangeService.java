package ips103.app.service.booking.change;

import java.util.List;

import ips103.app.domain.entity.Booking;
import ips103.app.service.exceptions.BusinessException;

/**
 * Use cases of the member who made a booking, to change it before it starts.
 */
public interface BookingChangeService {

    /**
     * Cancels a booking and gives every attendee their use back.
     *
     * @param memberId  the member signed in, who made the booking.
     * @param bookingId booking to cancel.
     * @param version   version of the booking that was read.
     * @return the cancelled booking.
     * @throws BusinessException if the booking cannot change, or the session is not
     *                           that member.
     */
    Booking cancel(long memberId, long bookingId, int version) throws BusinessException;

    /**
     * Replaces the attendees of a group booking: whoever leaves gets their use back
     * and whoever joins spends one.
     *
     * @param memberId    the member signed in, who made the booking.
     * @param bookingId   group booking to change.
     * @param version     version of the booking that was read.
     * @param attendeeIds everyone who will attend, the booker included.
     * @return the booking with its new attendees.
     * @throws BusinessException if the booking cannot change, a new attendee may not
     *                           attend, or the session is not that member.
     */
    Booking changeAttendees(long memberId, long bookingId, int version, List<Long> attendeeIds)
            throws BusinessException;
}
