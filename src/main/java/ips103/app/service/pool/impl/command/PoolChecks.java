package ips103.app.service.pool.impl.command;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.validation.ValidationResult;
import ips103.app.domain.value.FacilityType;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.exceptions.AccessDeniedException;
import ips103.app.service.exceptions.AccessDeniedException.Reason;
import ips103.app.service.exceptions.BusinessException;

/** Shared service checks, performed inside the command transaction. */
final class PoolChecks {
    private PoolChecks() {
    }

    static Employee employee(UnitOfWork work, long employeeId) throws BusinessException {
        if (employeeId <= 0)
            throw new BusinessException("Employee does not exist");
        return work.forEmployees().findById(employeeId)
                .orElseThrow(() -> new BusinessException("Employee does not exist"));
    }

    static Facility pool(UnitOfWork work, long poolId, Employee employee) throws BusinessException {
        if (poolId <= 0)
            throw invalidPool();
        Facility pool = work.forFacilities().findById(poolId).orElseThrow(PoolChecks::invalidPool);
        if (pool.getType() != FacilityType.POOL)
            throw invalidPool();
        if (employee.getWorkTeamId() == null || !employee.getWorkTeamId().equals(pool.getWorkTeamId()))
            throw new AccessDeniedException(Reason.ANOTHER_TEAM,
                    "Pool monitoring is limited to pools assigned to the employee's work team");
        return pool;
    }

    private static BusinessException invalidPool() {
        return new BusinessException(ValidationResult.valid().add("poolId", "pool.notPool"));
    }
}
