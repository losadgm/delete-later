package ips103.app.service.availability;

import java.util.List;

import ips103.app.domain.entity.WorkTeam;
import ips103.app.domain.value.AvailabilityStatus;

/**
 * A team with the facilities it covers and the availability of its employees.
 *
 * @param team          the team.
 * @param facilityNames names of the facilities it covers, empty if none.
 * @param employees     active employees of the team.
 */
public record TeamAvailability(WorkTeam team, List<String> facilityNames, List<EmployeeAvailability> employees) {

    /** @return how many of its employees are working at that moment. */
    public long workingCount() {
        return employees.stream().filter(employee -> employee.status() == AvailabilityStatus.WORKING).count();
    }
}