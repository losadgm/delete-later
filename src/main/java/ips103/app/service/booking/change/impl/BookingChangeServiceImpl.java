package ips103.app.service.booking.change.impl;

import java.time.Clock;
import java.util.List;

import ips103.app.domain.entity.Booking;
import ips103.app.service.CommandExecutor;
import ips103.app.service.booking.change.BookingChangeService;
import ips103.app.service.booking.change.impl.command.CancelBooking;
import ips103.app.service.booking.change.impl.command.ChangeAttendees;
import ips103.app.service.exceptions.BusinessException;

/**
 * Service of the changes to a booking.
 */
public final class BookingChangeServiceImpl implements BookingChangeService {
    private final CommandExecutor cx;
    private final Clock clock;

    /**
     * Creates the service.
     *
     * @param cx    executor of the commands.
     * @param clock clock that tells the current time.
     */
    public BookingChangeServiceImpl(CommandExecutor cx, Clock clock) {
        assert cx != null && clock != null : "the dependencies cannot be null";
        this.cx = cx;
        this.clock = clock;
    }

    /** {@inheritDoc} */
    @Override
    public Booking cancel(long memberId, long bookingId, int version) throws BusinessException {
        return cx.execute(new CancelBooking(memberId, bookingId, version, clock));
    }

    /** {@inheritDoc} */
    @Override
    public Booking changeAttendees(long memberId, long bookingId, int version, List<Long> attendeeIds)
            throws BusinessException {
        return cx.execute(new ChangeAttendees(memberId, bookingId, version, attendeeIds, clock));
    }
}
