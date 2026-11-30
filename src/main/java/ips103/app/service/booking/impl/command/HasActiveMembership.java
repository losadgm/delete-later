package ips103.app.service.booking.impl.command;

import ips103.app.domain.entity.Member;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;

/**
 * Command that tells whether the membership of a member is active, which booking
 * needs.
 */
@RequiresPermission(Permission.VIEW_OWN_BOOKINGS)
public final class HasActiveMembership implements Command<Boolean>, RequiresSelf {
    private final long memberId;

    /**
     * Creates the command.
     *
     * @param memberId the member signed in.
     */
    public HasActiveMembership(long memberId) {
        this.memberId = memberId;
    }

    /** {@inheritDoc} */
    @Override
    public Owner owner() {
        return Owner.fromMemberId(memberId);
    }

    /**
     * Reads the membership.
     *
     * @param work operations available during the command.
     * @return {@code true} if the member exists and is active.
     */
    @Override
    public Boolean execute(UnitOfWork work) {
        return work.forMembers().findById(memberId).map(Member::isActive).orElse(false);
    }
}
