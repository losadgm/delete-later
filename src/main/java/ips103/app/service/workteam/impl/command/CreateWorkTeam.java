package ips103.app.service.workteam.impl.command;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.validation.ValidationResult;
import ips103.app.domain.validation.WorkTeamCoveragePolicy;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;
import ips103.app.service.workteam.WorkTeamService.CreatedWorkTeam;

/**
 * Validates fresh data and saves the team and all assignments in one
 * transaction.
 */
@RequiresPermission(Permission.CREATE_WORK_TEAM)
public final class CreateWorkTeam implements Command<CreatedWorkTeam> {
    private final List<Long> employeeIds;
    private final List<Long> facilityIds;

    public CreateWorkTeam(List<Long> employeeIds, List<Long> facilityIds) {
        this.employeeIds = List.copyOf(new LinkedHashSet<>(employeeIds));
        this.facilityIds = List.copyOf(new LinkedHashSet<>(facilityIds));
    }

    @Override
    public CreatedWorkTeam execute(UnitOfWork work) throws BusinessException {
        ValidationResult validation = ValidationResult.valid();
        if (employeeIds.size() < 2)
            validation.add("members", "workTeam.members.minimum");
        if (facilityIds.isEmpty())
            validation.add("facilities", "workTeam.facilities.minimum");
        BusinessChecks.check(validation);

        List<Employee> employees = new ArrayList<>();
        List<Facility> facilities = new ArrayList<>();
        List<Schedule> schedules = new ArrayList<>();
        for (int index = 0; index < employeeIds.size(); index++) {
            long id = employeeIds.get(index);
            Optional<Employee> foundEmployee = id > 0 ? work.forEmployees().findById(id) : Optional.empty();
            String property = "members[" + index + "]";
            if (foundEmployee.isEmpty() || !foundEmployee.get().isActive()) {
                validation.add(property, "workTeam.members.unavailable");
                continue;
            }
            Employee employee = foundEmployee.get();
            if (employee.getWorkTeamId() != null)
                validation.add(property, "workTeam.members.assigned");
            Optional<Schedule> foundSchedule = work.forSchedules().findById(employee.getScheduleId());
            if (foundSchedule.isEmpty())
                validation.add(property, "workTeam.members.schedule");
            else
                schedules.add(foundSchedule.get());
            employees.add(employee);
        }
        for (int index = 0; index < facilityIds.size(); index++) {
            long id = facilityIds.get(index);
            Optional<Facility> foundFacility = id > 0 ? work.forFacilities().findById(id)
                    : Optional.empty();
            String property = "facilities[" + index + "]";
            if (foundFacility.isEmpty()) {
                validation.add(property, "workTeam.facilities.unavailable");
                continue;
            }
            Facility facility = foundFacility.get();
            if (facility.getWorkTeamId() != null)
                validation.add(property, "workTeam.facilities.assigned");
            facilities.add(facility);
        }
        validation.addAll(WorkTeamCoveragePolicy.validate(schedules));
        BusinessChecks.check(validation);

        String name;
        do {
            name = "Team " + UUID.randomUUID();
        } while (work.forWorkTeams().nameExists(name));
        long teamId = work.forWorkTeams().create(name);
        for (Employee employee : employees) {
            employee.setWorkTeamId(teamId);
            work.forEmployees().update(employee);
        }
        for (Facility facility : facilities) {
            facility.setWorkTeamId(teamId);
            work.forFacilities().updateTeam(facility);
        }
        return new CreatedWorkTeam(teamId, name);
    }
}
