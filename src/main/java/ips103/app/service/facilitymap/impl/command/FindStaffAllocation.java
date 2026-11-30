package ips103.app.service.facilitymap.impl.command;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.Schedule;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.facilitymap.FacilityMapService.FacilityStaffing;
import ips103.app.service.facilitymap.FacilityMapService.StaffMember;
import ips103.app.service.facilitymap.FacilityMapService.TeamInfo;

/**
 * Command that reads how the staff is allocated to every facility: its team, who
 * of the team works now and how many tickets each one holds.
 */
@RequiresPermission(Permission.VIEW_STAFF_ALLOCATION)
public final class FindStaffAllocation implements Command<List<FacilityStaffing>> {

    private final Clock clock;

    /**
     * Creates the command.
     *
     * @param clock clock that tells the current time.
     */
    public FindStaffAllocation(Clock clock) {
        assert clock != null : "the clock cannot be null";
        this.clock = clock;
    }

    /**
     * Reads the team of each facility, each team once.
     *
     * @param work operations available during the command.
     * @return the allocation of each facility.
     */
    @Override
    public List<FacilityStaffing> execute(UnitOfWork work) {
        LocalDateTime now = LocalDateTime.now(clock);
        Map<Long, Optional<TeamInfo>> teams = new HashMap<>();
        return work.forFacilities().findAll().stream()
                .map(facility -> new FacilityStaffing(facility.getId(), teamOf(work, facility, now, teams)))
                .toList();
    }

    private static Optional<TeamInfo> teamOf(UnitOfWork work, Facility facility, LocalDateTime now,
            Map<Long, Optional<TeamInfo>> teams) {
        if (facility.getWorkTeamId() == null)
            return Optional.empty();
        return teams.computeIfAbsent(facility.getWorkTeamId(), id -> work.forWorkTeams().findById(id)
                .map(team -> new TeamInfo(team.getId(), team.getName(), work.forEmployees()
                        .findActiveByWorkTeam(team.getId()).stream().map(employee -> memberOf(work, employee, now))
                        .toList())));
    }

    private static StaffMember memberOf(UnitOfWork work, Employee employee, LocalDateTime now) {
        boolean scheduled = work.forSchedules().findById(employee.getScheduleId())
                .filter((Schedule schedule) -> schedule.worksAt(now)).isPresent();
        boolean away = work.forLeaveRequests().findByEmployee(employee.getId()).stream()
                .anyMatch(request -> request.keepsAwayOn(now.toLocalDate()));
        return new StaffMember(employee.getId(), employee.getName() + " " + employee.getSurname(), employee.getEmail(),
                scheduled && !away, work.forTickets().countUnclosedAssignedTo(employee.getId()));
    }
}
