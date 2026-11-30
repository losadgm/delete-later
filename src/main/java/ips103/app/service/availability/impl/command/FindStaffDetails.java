package ips103.app.service.availability.impl.command;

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
import ips103.app.service.availability.EmployeeDetails;
import ips103.app.service.availability.impl.command.utils.StaffAvailability;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that gives the details of one employee for a time range: its shift,
 * status, team, facilities and open tickets.
 */
@RequiresPermission(Permission.VIEW_STAFF_AVAILABILITY)
public final class FindStaffDetails implements Command<EmployeeDetails> {

    private final long employeeId;
    private final TimeRange range;

    /**
     * Creates the command.
     *
     * @param employeeId id of the employee.
     * @param range      day and time range to check.
     */
    public FindStaffDetails(long employeeId, TimeRange range) {
        assert range != null : "the range cannot be null";

        this.employeeId = employeeId;
        this.range = range;
    }

    @Override
    public EmployeeDetails execute(UnitOfWork work) throws BusinessException {
        BusinessChecks.check(range.validate());
        Employee employee = BusinessChecks.requirePresent(work.forEmployees().findById(employeeId),
                "Employee " + employeeId + " does not exist");
        EmployeeAvailability availability = StaffAvailability.of(work, employee, range);

        String teamName = null;
        List<String> facilityNames = List.of();
        if (employee.getWorkTeamId() != null) {
            long teamId = employee.getWorkTeamId();
            teamName = work.forWorkTeams().findById(teamId).map(WorkTeam::getName).orElse(null);
            facilityNames = work.forFacilities().findAll().stream()
                    .filter(facility -> Objects.equals(facility.getWorkTeamId(), teamId))
                    .map(Facility::getName).toList();
        }
        int openTickets = work.forTickets().countUnclosedAssignedTo(employeeId);
        return new EmployeeDetails(availability, teamName, facilityNames, openTickets);
    }
}