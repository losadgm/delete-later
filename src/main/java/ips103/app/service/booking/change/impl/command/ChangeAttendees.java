package ips103.app.service.booking.change.impl.command;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import ips103.app.domain.entity.Booking;
import ips103.app.domain.entity.BookingAttendee;
import ips103.app.domain.validation.booking.BookingPolicy;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.booking.change.impl.command.utils.OwnBooking;
import ips103.app.service.booking.impl.command.utils.Attendance;
import ips103.app.service.booking.impl.command.utils.BookingFactsReader;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that replaces the attendees of a group booking: whoever leaves gets
 * their use back and whoever joins spends one.
 */
@RequiresPermission(Permission.CHANGE_ATTENDEES)
public final class ChangeAttendees implements Command<Booking>, RequiresSelf {
    private final long memberId;
    private final long bookingId;
    private final int version;
    private final List<Long> attendeeIds;
    private final Clock clock;

    /**
     * Creates the command.
     *
     * @param memberId    member who made the booking.
     * @param bookingId   group booking to change.
     * @param version     version that was read.
     * @param attendeeIds everyone who will attend, the booker included.
     * @param clock       clock that tells the current time.
     */
    public ChangeAttendees(long memberId, long bookingId, int version, List<Long> attendeeIds,
            Clock clock) {
        assert attendeeIds != null : "the attendees cannot be null";
        assert clock != null : "the clock cannot be null";
        this.memberId = memberId;
        this.bookingId = bookingId;
        this.version = version;
        this.attendeeIds = List.copyOf(attendeeIds);
        this.clock = clock;
    }

    /** {@inheritDoc} */
    @Override
    public Owner owner() {
        return Owner.fromMemberId(memberId);
    }

    /**
     * Checks the new list and the members who join, then moves the uses and saves
     * the attendees.
     *
     * @param work operations available during the command.
     * @return the booking with its new attendees.
     * @throws BusinessException with every broken rule, if any.
     */
    @Override
    public Booking execute(UnitOfWork work) throws BusinessException {
        LocalDateTime now = LocalDateTime.now(clock);
        Booking booking = OwnBooking.read(work, memberId, bookingId, version, now);
        booking.setUpdatedAt(now);
        Map<Long, BookingAttendee> current = booking.getAttendees().stream()
                .collect(Collectors.toMap(BookingAttendee::getMemberId, Function.identity()));
        List<Long> joining = attendeeIds.stream().filter(id -> !current.containsKey(id)).toList();
        // The booking as it would be, checked with the rules of changing attendees:
        // only the members who join are checked as attendees.
        Booking candidate = new Booking(booking.getId(), booking.getVersion(), booking.getFacilityId(),
                booking.getBookerId(), booking.getKind(), booking.getStatus(), booking.getCreatedAt(),
                booking.getUpdatedAt(), new ArrayList<>(attendeeIds.stream()
                        .map(id -> new BookingAttendee(0, 0, booking.getId(), id, 0)).toList()),
                new ArrayList<>(booking.getSlots()));
        BusinessChecks.check(BookingPolicy.TO_CHANGE_ATTENDEES.check(
                BookingFactsReader.toChangeAttendees(work, candidate, joining, now)));

        current.values().stream().filter(attendee -> !attendeeIds.contains(attendee.getMemberId()))
                .forEach(leaving -> Attendance.giveBack(work, leaving));
        List<BookingAttendee> attendees = new ArrayList<>();
        for (long id : attendeeIds)
            attendees.add(current.containsKey(id) ? current.get(id) : Attendance.spend(work, id, booking.getFacilityId()));
        booking.setAttendees(attendees);
        work.forBookings().update(booking);
        return booking;
    }
}
