package ips103.app.service.booking.change.impl.command;

import java.time.Clock;
import java.time.LocalDateTime;

import ips103.app.domain.entity.Booking;
import ips103.app.domain.value.BookingStatus;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.booking.change.impl.command.utils.OwnBooking;
import ips103.app.service.booking.impl.command.utils.Attendance;
import ips103.app.service.exceptions.BusinessException;

/**
 * Command that cancels a booking and gives every attendee their use back.
 */
@RequiresPermission(Permission.CANCEL_BOOKING)
public final class CancelBooking implements Command<Booking>, RequiresSelf {
    private final long memberId;
    private final long bookingId;
    private final int version;
    private final Clock clock;

    /**
     * Creates the command.
     *
     * @param memberId  member who made the booking.
     * @param bookingId booking to cancel.
     * @param version   version that was read.
     * @param clock     clock that tells the current time.
     */
    public CancelBooking(long memberId, long bookingId, int version, Clock clock) {
        assert clock != null : "the clock cannot be null";
        this.memberId = memberId;
        this.bookingId = bookingId;
        this.version = version;
        this.clock = clock;
    }

    /** {@inheritDoc} */
    @Override
    public Owner owner() {
        return Owner.fromMemberId(memberId);
    }

    /**
     * Cancels the booking.
     *
     * @param work operations available during the command.
     * @return the cancelled booking.
     * @throws BusinessException if it cannot change.
     */
    @Override
    public Booking execute(UnitOfWork work) throws BusinessException {
        LocalDateTime now = LocalDateTime.now(clock);
        Booking booking = OwnBooking.read(work, memberId, bookingId, version, now);
        booking.setUpdatedAt(now);
        booking.getAttendees().forEach(attendee -> Attendance.giveBack(work, attendee));
        booking.setStatus(BookingStatus.CANCELLED);
        work.forBookings().update(booking);
        return booking;
    }
}
