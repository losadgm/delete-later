package ips103.app.service.pool.impl.command;

import java.util.Comparator;
import java.util.List;

import ips103.app.domain.entity.Facility;
import ips103.app.domain.value.FacilityType;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;

/** Lists only pools assigned to the employee's current team. */
@RequiresPermission(Permission.MONITOR_POOL)
public record ListPools(long employeeId) implements Command<List<Facility>>, RequiresSelf {
    @Override
    public List<Facility> execute(UnitOfWork work) throws BusinessException {
        var employee = PoolChecks.employee(work, employeeId);
        return work.forFacilities().findAll().stream()
                .filter(facility -> facility.getType() == FacilityType.POOL)
                .filter(facility -> employee.getWorkTeamId() != null
                        && employee.getWorkTeamId().equals(facility.getWorkTeamId()))
                .sorted(Comparator.comparingLong(Facility::getId)).toList();
    }

    @Override
    public Owner owner() {
        return Owner.fromEmployeeId(employeeId);
    }
}
