package ips103.app.service.availability;

import java.util.List;

import ips103.app.domain.entity.Facility;

/**
 * A facility with the team that covers it and the availability of its employees.
 *
 * @param facility  the facility.
 * @param teamName  name of the team that covers it, null when no team does.
 * @param employees active employees of that team, empty when no team covers it.
 */
public record FacilityAvailability(Facility facility, String teamName, List<EmployeeAvailability> employees) {
}