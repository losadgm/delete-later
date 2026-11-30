package ips103.app.service.pool.impl.command;

import java.util.Optional;

import ips103.app.domain.entity.PoolMeasurement;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;

/** Reads an assigned pool's latest measurement after checking the current teams. */
@RequiresPermission(Permission.MONITOR_POOL)
public record FindLatestMeasurement(long employeeId, long poolId)
        implements Command<Optional<PoolMeasurement>>, RequiresSelf {
    @Override
    public Optional<PoolMeasurement> execute(UnitOfWork work) throws BusinessException {
        var employee = PoolChecks.employee(work, employeeId);
        PoolChecks.pool(work, poolId, employee);
        return work.forPoolMeasurements().findLatest(poolId);
    }

    @Override
    public Owner owner() {
        return Owner.fromEmployeeId(employeeId);
    }
}
