package ips103.app.service.availability;

import java.util.List;

import ips103.app.domain.value.TimeRange;
import ips103.app.service.exceptions.BusinessException;

/** Administrator use cases to check the availability of the staff. */
public interface AvailabilityService {

    /**
     * Lists every facility with the team that covers it and the availability of
     * the active employees of that team.
     *
     * @param range day and time range to check.
     * @return one entry per facility.
     * @throws BusinessException if the range is not valid or the data of an
     *                           employee cannot be read.
     */
    List<FacilityAvailability> byFacility(TimeRange range) throws BusinessException;

    /**
     * Lists every team with the facilities it covers and the availability of its
     * active employees.
     *
     * @param range day and time range to check.
     * @return one entry per team.
     * @throws BusinessException if the range is not valid or the data of an
     *                           employee cannot be read.
     */
    List<TeamAvailability> byTeam(TimeRange range) throws BusinessException;

    /**
     * Gives the details of one employee for the range checked.
     *
     * @param employeeId id of the employee.
     * @param range      day and time range to check.
     * @return the details of the employee.
     * @throws BusinessException if the range is not valid or the employee does
     *                           not exist.
     */
    EmployeeDetails details(long employeeId, TimeRange range) throws BusinessException;
}