package ips103.app.service.availability;

import java.util.List;

/**
 * What the administrator sees about one employee at a moment.
 *
 * @param availability  the employee with its shift and status at that moment.
 * @param teamName      name of its team, null when it has none.
 * @param facilityNames facilities covered by its team, empty if none.
 * @param openTickets   tickets assigned to it that are not closed.
 */
public record EmployeeDetails(EmployeeAvailability availability, String teamName, List<String> facilityNames,
        int openTickets) {
}