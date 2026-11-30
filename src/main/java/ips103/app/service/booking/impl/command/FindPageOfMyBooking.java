package ips103.app.service.booking.impl.command;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

import ips103.app.domain.value.BookingCriteria;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;

/**
 * Command that tells on which page of the bookings of a member a booking falls,
 * with the filter and the sort of a criteria.
 */
@RequiresPermission(Permission.VIEW_OWN_BOOKINGS)
public final class FindPageOfMyBooking implements Command<Optional<Integer>>, RequiresSelf {
    private final long memberId;
    private final BookingCriteria criteria;
    private final long bookingId;
    private final int size;
    private final Clock clock;

    /**
     * Creates the command.
     *
     * @param memberId  the member signed in.
     * @param criteria  filter and sort of the bookings.
     * @param bookingId the booking to find.
     * @param size      bookings per page.
     * @param clock     clock that tells the current time, which tells the bookings
     *                  that are done.
     */
    public FindPageOfMyBooking(long memberId, BookingCriteria criteria, long bookingId, int size, Clock clock) {
        assert criteria != null && clock != null : "the criteria and the clock cannot be null";
        assert size > 0 : "a page holds at least one booking";
        this.memberId = memberId;
        this.criteria = criteria;
        this.bookingId = bookingId;
        this.size = size;
        this.clock = clock;
    }

    /** {@inheritDoc} */
    @Override
    public Owner owner() {
        return Owner.fromMemberId(memberId);
    }

    /**
     * Finds the page.
     *
     * @param work operations available during the command.
     * @return the page, from 0, or empty when the member does not attend the booking
     *         or the filter leaves it out.
     */
    @Override
    public Optional<Integer> execute(UnitOfWork work) {
        LocalDateTime now = LocalDateTime.now(clock);
        return work.forBookings().findById(bookingId)
                .filter(booking -> booking.attendeeIds().contains(memberId) && criteria.matches(booking, now))
                .map(booking -> (int) (work.forBookings().countOfMemberBefore(memberId, criteria, now, booking)
                        / size));
    }
}
