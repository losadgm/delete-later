package ips103.app.service.facilitymap.impl.command;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.booking.impl.command.FindAvailability;
import ips103.app.service.facilitymap.FacilityMapService.FacilityStatus;
import ips103.app.service.facilitymap.impl.command.utils.StatusReader;

/**
 * Command that reads how every facility is now and whether it can be booked today,
 * for the club: the day of each facility as the timeline of bookings reads it, with
 * nobody attending, so only the rules of the time and of the facilities count.
 */
@RequiresPermission(Permission.VIEW_FACILITY_MAP)
public final class FindFacilityStatuses implements Command<List<FacilityStatus>> {

    private final Clock clock;

    /**
     * Creates the command.
     *
     * @param clock clock that tells the current time.
     */
    public FindFacilityStatuses(Clock clock) {
        assert clock != null : "the clock cannot be null";
        this.clock = clock;
    }

    /**
     * Reads the day of every facility and turns it into its status.
     *
     * @param work operations available during the command.
     * @return the status of each facility.
     */
    @Override
    public List<FacilityStatus> execute(UnitOfWork work) {
        LocalDateTime now = LocalDateTime.now(clock);
        return StatusReader.statusesOf(FindAvailability.forTheClub(now.toLocalDate(), clock).execute(work), now);
    }
}
