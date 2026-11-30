package ips103.app.service.facilitymap.impl.command;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.value.BookingKind;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.booking.impl.command.FindAvailability;
import ips103.app.service.facilitymap.FacilityMapService.FacilityStatus;
import ips103.app.service.facilitymap.impl.command.utils.StatusReader;

/**
 * Command that reads how every facility is now and whether the member signed in
 * can book it today: the day of each facility as the timeline of that member reads
 * it, so the rules of the member count too.
 */
@RequiresPermission(Permission.VIEW_FACILITY_MAP)
public final class FindFacilityStatusesOfMember implements Command<List<FacilityStatus>>, RequiresSelf {

    private final long memberId;
    private final Clock clock;

    /**
     * Creates the command.
     *
     * @param memberId the member signed in.
     * @param clock    clock that tells the current time.
     */
    public FindFacilityStatusesOfMember(long memberId, Clock clock) {
        assert clock != null : "the clock cannot be null";
        this.memberId = memberId;
        this.clock = clock;
    }

    /** {@inheritDoc} */
    @Override
    public Owner owner() {
        return Owner.fromMemberId(memberId);
    }

    /**
     * Reads the day of every facility for the member and turns it into its status.
     *
     * @param work operations available during the command.
     * @return the status of each facility.
     */
    @Override
    public List<FacilityStatus> execute(UnitOfWork work) {
        LocalDateTime now = LocalDateTime.now(clock);
        return StatusReader.statusesOf(new FindAvailability(memberId, BookingKind.INDIVIDUAL, List.of(),
                Optional.empty(), now.toLocalDate(), clock).execute(work), now);
    }
}
