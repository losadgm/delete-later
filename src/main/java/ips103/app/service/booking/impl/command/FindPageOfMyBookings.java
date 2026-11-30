package ips103.app.service.booking.impl.command;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import ips103.app.domain.entity.Booking;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.validation.booking.BookingPolicy;
import ips103.app.domain.validation.booking.ChangeFacts;
import ips103.app.domain.validation.booking.Stretch;
import ips103.app.domain.value.BookingCriteria;
import ips103.app.domain.value.Page;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.booking.BookingService.Attendee;
import ips103.app.service.booking.BookingService.BookingSummary;
import ips103.app.service.booking.impl.command.utils.MemberHandles;

/**
 * Command that returns a page of the bookings a member attends, filtered by kind
 * and state and sorted as the criteria says, each one with its names and its state.
 */
@RequiresPermission(Permission.VIEW_OWN_BOOKINGS)
public final class FindPageOfMyBookings implements Command<Page<BookingSummary>>, RequiresSelf {
    private final long memberId;
    private final BookingCriteria criteria;
    private final int page;
    private final int size;
    private final Clock clock;

    /**
     * Creates the command.
     *
     * @param memberId the member signed in.
     * @param criteria filter and sort of the bookings.
     * @param page     page number, starting at 0.
     * @param size     bookings per page.
     * @param clock    clock that tells the current time, which tells the bookings
     *                 that are done.
     */
    public FindPageOfMyBookings(long memberId, BookingCriteria criteria, int page, int size, Clock clock) {
        assert criteria != null && clock != null : "the criteria and the clock cannot be null";
        assert page >= 0 && size > 0 : "the page starts at 0 and holds at least one booking";
        this.memberId = memberId;
        this.criteria = criteria;
        this.page = page;
        this.size = size;
        this.clock = clock;
    }

    /** {@inheritDoc} */
    @Override
    public Owner owner() {
        return Owner.fromMemberId(memberId);
    }

    /**
     * Reads the page, with the name of each facility and each member already found.
     *
     * @param work operations available during the command.
     * @return the page, with the total of bookings that match.
     */
    @Override
    public Page<BookingSummary> execute(UnitOfWork work) {
        LocalDateTime now = LocalDateTime.now(clock);
        Page<Booking> page = work.forBookings().findPageOfMember(memberId, criteria, now, this.page, size);
        Map<Long, String> facilities = new HashMap<>();
        Map<Long, Attendee> members = new HashMap<>();
        List<BookingSummary> summaries = page.getContent().stream()
                .map(booking -> summaryOf(work, booking, now, facilities, members)).toList();
        return new Page<>(summaries, page.getNumber(), page.getSize(), page.getTotalElements());
    }

    /**
     * A booking with its names and why the member cannot change it, by the same rules
     * that refuse the change; each facility and member is read once per page.
     */
    private BookingSummary summaryOf(UnitOfWork work, Booking booking, LocalDateTime now,
            Map<Long, String> facilities, Map<Long, Attendee> members) {
        String facility = facilities.computeIfAbsent(booking.getFacilityId(), id -> work.forFacilities().findById(id)
                .map(Facility::getName).orElse("#" + id));
        List<Attendee> attendees = booking.attendeeIds().stream()
                .map(id -> members.computeIfAbsent(id, member -> attendeeOf(work, member))).toList();
        Attendee booker = members.computeIfAbsent(booking.getBookerId(), member -> attendeeOf(work, member));
        BookingSummary.State state = !booking.isActive() ? BookingSummary.State.CANCELLED
                : booking.hasStarted(now) ? BookingSummary.State.DONE : BookingSummary.State.ACTIVE;
        return new BookingSummary(booking.getId(), booking.getVersion(), booking.getFacilityId(), facility,
                booking.getKind(), booking.orderedSlots().stream()
                        .map(slot -> new Stretch(slot.getStart(), slot.getEnd())).toList(),
                state, booker, attendees,
                booking.getCreatedAt(), booking.getUpdatedAt(),
                BookingPolicy.TO_CHANGE.codes(new ChangeFacts(booking, memberId, booking.getVersion(), now)));
    }

    /** A member as a booking names them, whatever their membership is now; an erased one keeps no name. */
    private static Attendee attendeeOf(UnitOfWork work, long memberId) {
        return work.forMembers().findById(memberId)
                .map(member -> member.person().isErased() ? new Attendee(memberId, Optional.empty(), "", true)
                        : new Attendee(memberId, MemberHandles.usernameOf(work, member),
                                MemberHandles.shortNameOf(member), false))
                .orElse(new Attendee(memberId, Optional.empty(), "", false));
    }
}
