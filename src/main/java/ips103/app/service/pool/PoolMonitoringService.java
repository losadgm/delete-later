package ips103.app.service.pool;

import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.PoolMeasurement;
import ips103.app.domain.value.PoolReadings;
import ips103.app.service.exceptions.BusinessException;

/** Pool monitoring operations available to the signed-in employee. */
public interface PoolMonitoringService {
    /** Pools assigned to the signed-in employee's team, ordered by identifier. */
    List<Facility> listPools() throws BusinessException;

    /** Latest measurement of a pool assigned to the employee's team, empty if unmeasured. */
    Optional<PoolMeasurement> latestMeasurement(long poolId) throws BusinessException;

    /**
     * Saves valid readings using the session employee and application clock.
     * The pool must be assigned to the employee's current team.
     * Concerning readings create or append a pool-water ticket report in the same transaction.
     */
    PoolMeasurement recordMeasurement(long poolId, PoolReadings readings) throws BusinessException;
}
