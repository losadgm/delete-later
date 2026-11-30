package ips103.app.service.booking.impl.command;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import ips103.app.domain.entity.Booking;
import ips103.app.domain.entity.BookingAttendee;
import ips103.app.domain.validation.booking.Stretch;
import ips103.app.domain.value.BookingKind;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.booking.impl.command.utils.Attendance;
import ips103.app.service.booking.impl.command.utils.NewBooking;
import ips103.app.service.exceptions.BusinessException;

/**
 * Command that books a facility for a member alone or for a group, spending one
 * use of each attendee.
 */
@RequiresPermission(Permission.BOOK_FACILITY)
public final class BookFacility implements Command<Booking>, RequiresSelf {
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
    public BookFacility(long bookerId, long facilityId, BookingKind kind, List<Stretch> slots,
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
     * Checks every rule of the bookings and, if they all hold, spends the uses and
     * saves the booking.
     *
     * @param work operations available during the command.
     * @return the booking, with the pass of each use.
     * @throws BusinessException with every broken rule, if any.
     */
    @Override
    public Booking execute(UnitOfWork work) throws BusinessException {
        Booking booking = NewBooking.checked(work, LocalDateTime.now(clock), bookerId, facilityId, kind,
                slots, attendeeIds);

        List<BookingAttendee> attendees = new ArrayList<>();
        for (long memberId : attendeeIds)
            attendees.add(Attendance.spend(work, memberId, facilityId));
        booking.setAttendees(attendees);
        return work.forBookings().save(booking);
    }
}
