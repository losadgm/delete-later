package ips103.app.service.availability.impl;

import java.util.List;

import ips103.app.domain.value.TimeRange;
import ips103.app.service.CommandExecutor;
import ips103.app.service.availability.AvailabilityService;
import ips103.app.service.availability.EmployeeDetails;
import ips103.app.service.availability.FacilityAvailability;
import ips103.app.service.availability.TeamAvailability;
import ips103.app.service.availability.impl.command.FindStaffDetails;
import ips103.app.service.availability.impl.command.ListAvailabilityByFacility;
import ips103.app.service.availability.impl.command.ListAvailabilityByTeam;
import ips103.app.service.exceptions.BusinessException;

/** Runs the staff availability use cases as commands. */
public final class AvailabilityServiceImpl implements AvailabilityService {
    private final CommandExecutor commands;

    public AvailabilityServiceImpl(CommandExecutor commands) {
        assert commands != null : "the executor cannot be null";

        this.commands = commands;
    }

    @Override
    public List<FacilityAvailability> byFacility(TimeRange range) throws BusinessException {
        return commands.execute(new ListAvailabilityByFacility(range));
    }

    @Override
    public List<TeamAvailability> byTeam(TimeRange range) throws BusinessException {
        return commands.execute(new ListAvailabilityByTeam(range));
    }

    @Override
    public EmployeeDetails details(long employeeId, TimeRange range) throws BusinessException {
        return commands.execute(new FindStaffDetails(employeeId, range));
    }
}