package ips103.app.service.facilitymap.impl;

import java.time.Clock;
import java.util.List;

import ips103.app.service.CommandExecutor;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.facilitymap.FacilityMapService;
import ips103.app.service.facilitymap.impl.command.FindFacilityStatuses;
import ips103.app.service.facilitymap.impl.command.FindFacilityStatusesOfMember;
import ips103.app.service.facilitymap.impl.command.FindStaffAllocation;
import ips103.app.service.facilitymap.impl.command.ListFacilityTickets;

/**
 * Use cases of the club map, run through the executor of the composition.
 */
public class FacilityMapServiceImpl implements FacilityMapService {

    private final CommandExecutor cx;
    private final Clock clock;

    /**
     * Creates the service.
     *
     * @param cx    executor that runs the commands.
     * @param clock clock that tells the current time.
     */
    public FacilityMapServiceImpl(CommandExecutor cx, Clock clock) {
        assert cx != null && clock != null : "the executor and the clock are needed";
        this.cx = cx;
        this.clock = clock;
    }

    /** {@inheritDoc} */
    @Override
    public List<FacilityStatus> statuses() throws BusinessException {
        return cx.execute(new FindFacilityStatuses(clock));
    }

    /** {@inheritDoc} */
    @Override
    public List<FacilityStatus> statusesOf(long memberId) throws BusinessException {
        return cx.execute(new FindFacilityStatusesOfMember(memberId, clock));
    }

    /** {@inheritDoc} */
    @Override
    public List<FacilityTicket> tickets() throws BusinessException {
        return cx.execute(new ListFacilityTickets());
    }

    /** {@inheritDoc} */
    @Override
    public List<FacilityStaffing> staffing() throws BusinessException {
        return cx.execute(new FindStaffAllocation(clock));
    }
}
