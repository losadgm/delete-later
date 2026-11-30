package ips103.app.service.booking.impl.command;

import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that counts the uses a member has left on their passes.
 */
@RequiresPermission(Permission.VIEW_OWN_BOOKINGS)
public final class CountUsesLeft implements Command<Integer>, RequiresSelf {
    private final long memberId;
    private final Long facilityId;

    /**
     * Creates the command.
     *
     * @param memberId the member signed in.
     */
    public CountUsesLeft(long memberId) {
        this.memberId = memberId;
        this.facilityId = null;
    }

    public CountUsesLeft(long memberId, long facilityId) {
        this.memberId = memberId;
        this.facilityId = facilityId;
    }

    /** {@inheritDoc} */
    @Override
    public Owner owner() {
        return Owner.fromMemberId(memberId);
    }

    /**
     * Counts the uses.
     *
     * @param work operations available during the command.
     * @return the uses left.
     */
    @Override
    public Integer execute(UnitOfWork work) throws BusinessException {
        if (facilityId == null) return work.forPasses().usesLeftOf(memberId);
        BusinessChecks.check(facilityId > 0, "facilityId", "booking.facility.required");
        BusinessChecks.requirePresent(work.forFacilities().findById(facilityId),
                "facilityId", "booking.facility.missing");
        return work.forPasses().usesLeftOf(memberId, facilityId);
    }
}
