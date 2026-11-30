package ips103.app.service.booking.impl.command;

import java.util.List;

import ips103.app.domain.entity.Booking;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;

/**
 * Command that lists the bookings a member attends, latest first.
 */
@RequiresPermission(Permission.VIEW_OWN_BOOKINGS)
public final class ListMyBookings implements Command<List<Booking>>, RequiresSelf {
    private final long memberId;

    /**
     * Creates the command.
     *
     * @param memberId the member signed in.
     */
    public ListMyBookings(long memberId) {
        this.memberId = memberId;
    }

    /** {@inheritDoc} */
    @Override
    public Owner owner() {
        return Owner.fromMemberId(memberId);
    }

    /**
     * Lists the bookings.
     *
     * @param work operations available during the command.
     * @return the bookings, cancelled ones included.
     */
    @Override
    public List<Booking> execute(UnitOfWork work) {
        return work.forBookings().findOfMember(memberId);
    }
}
