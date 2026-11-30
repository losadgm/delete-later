package ips103.app.service.availability.impl.command;

import java.util.ArrayList;
import java.util.List;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.WorkTeam;
import ips103.app.domain.value.TimeRange;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.availability.EmployeeAvailability;
import ips103.app.service.availability.FacilityAvailability;
import ips103.app.service.availability.impl.command.utils.StaffAvailability;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that lists every facility with the team that covers it and the
 * availability of its employees for a time range.
 */
@RequiresPermission(Permission.VIEW_STAFF_AVAILABILITY)
public final class ListAvailabilityByFacility implements Command<List<FacilityAvailability>> {

    private final TimeRange range;

    /**
     * Creates the command.
     *
     * @param range day and time range to check.
     */
    public ListAvailabilityByFacility(TimeRange range) {
        assert range != null : "the range cannot be null";

        this.range = range;
    }

    @Override
    public List<FacilityAvailability> execute(UnitOfWork work) throws BusinessException {
        BusinessChecks.check(range.validate());
        List<FacilityAvailability> result = new ArrayList<>();
        for (Facility facility : work.forFacilities().findAll()) {
            if (facility.getWorkTeamId() == null) {
                result.add(new FacilityAvailability(facility, null, List.of()));
                continue;
            }
            long teamId = facility.getWorkTeamId();
            String teamName = work.forWorkTeams().findById(teamId).map(WorkTeam::getName).orElse(null);
            List<EmployeeAvailability> employees = new ArrayList<>();
            for (Employee employee : work.forEmployees().findActiveByWorkTeam(teamId))
                employees.add(StaffAvailability.of(work, employee, range));
            result.add(new FacilityAvailability(facility, teamName, employees));
        }
        return result;
    }
}