package ips103.app.service.availability.impl.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.WorkTeam;
import ips103.app.domain.value.TimeRange;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.availability.EmployeeAvailability;
import ips103.app.service.availability.TeamAvailability;
import ips103.app.service.availability.impl.command.utils.StaffAvailability;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that lists every team with the facilities it covers and the
 * availability of its employees for a time range.
 */
@RequiresPermission(Permission.VIEW_STAFF_AVAILABILITY)
public final class ListAvailabilityByTeam implements Command<List<TeamAvailability>> {

    private final TimeRange range;

    /**
     * Creates the command.
     *
     * @param range day and time range to check.
     */
    public ListAvailabilityByTeam(TimeRange range) {
        assert range != null : "the range cannot be null";

        this.range = range;
    }

    @Override
    public List<TeamAvailability> execute(UnitOfWork work) throws BusinessException {
        BusinessChecks.check(range.validate());
        List<Facility> facilities = work.forFacilities().findAll();
        List<TeamAvailability> result = new ArrayList<>();
        for (WorkTeam team : work.forWorkTeams().findAll()) {
            List<String> covered = facilities.stream()
                    .filter(facility -> Objects.equals(facility.getWorkTeamId(), team.getId()))
                    .map(Facility::getName).toList();
            List<EmployeeAvailability> employees = new ArrayList<>();
            for (Employee employee : work.forEmployees().findActiveByWorkTeam(team.getId()))
                employees.add(StaffAvailability.of(work, employee, range));
            result.add(new TeamAvailability(team, covered, employees));
        }
        return result;
    }
}