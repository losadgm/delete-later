package ips103.app.service.booking.impl.command;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import ips103.app.domain.entity.Booking;
import ips103.app.domain.validation.booking.Stretch;
import ips103.app.domain.value.BookingKind;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.booking.impl.command.utils.NewBooking;
import ips103.app.service.exceptions.BusinessException;

/**
 * Command that checks whether a booking can be made, with every rule booking
 * checks, without making it: nothing is saved and no use is spent.
 */
@RequiresPermission(Permission.BOOK_FACILITY)
public final class CheckBooking implements Command<Booking>, RequiresSelf {
    private final long bookerId;
    private final long facilityId;
    private final BookingKind kind;
    private final List<Stretch> slots;
    private final List<Long> attendeeIds;
    private final Clock clock;

    /**
     * Creates the command.
     *
     * @param bookerId    member who books.
     * @param facilityId  facility to book.
     * @param kind        individual or group.
     * @param slots       its slots, each a stretch of whole hours.
     * @param attendeeIds everyone attending, the booker included.
     * @param clock       clock that tells the current time.
     */
    public CheckBooking(long bookerId, long facilityId, BookingKind kind, List<Stretch> slots,
            List<Long> attendeeIds, Clock clock) {
        assert kind != null && slots != null : "the booking needs a kind and its slots";
        assert attendeeIds != null : "the attendees cannot be null";
        assert clock != null : "the clock cannot be null";
        this.bookerId = bookerId;
        this.facilityId = facilityId;
        this.kind = kind;
        this.slots = List.copyOf(slots);
        this.attendeeIds = List.copyOf(attendeeIds);
        this.clock = clock;
    }

    /** {@inheritDoc} */
    @Override
    public Owner owner() {
        return Owner.fromMemberId(bookerId);
    }

    /**
     * Checks every rule of the bookings.
     *
     * @param work operations available during the command.
     * @return the booking that would be made, not saved.
     * @throws BusinessException with every broken rule, if any.
     */
    @Override
    public Booking execute(UnitOfWork work) throws BusinessException {
        return NewBooking.checked(work, LocalDateTime.now(clock), bookerId, facilityId, kind, slots,
                attendeeIds);
    }
}
