package ips103.app.service.workteam;

import java.util.List;

import ips103.app.service.exceptions.BusinessException;

/** Administrator use cases for work teams. */
public interface WorkTeamService {
    /**
     * Creates a named team and assigns its employees and facilities atomically.
     * Requires two distinct active, unassigned employees, at least one unassigned
     * facility, and some employee presence on every day Monday through Saturday.
     */
    CreatedWorkTeam create(List<Long> employeeIds, List<Long> facilityIds) throws BusinessException;

    /** The generated identity of a newly created work team. */
    record CreatedWorkTeam(long id, String name) {
    }
}
