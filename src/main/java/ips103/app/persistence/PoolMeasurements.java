package ips103.app.persistence;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.PoolMeasurement;
import ips103.app.domain.value.PoolReadings;

/** Append-only measurements; old submissions are retained. */
public interface PoolMeasurements {
    /** Stores a complete reading and returns its generated identifier. */
    PoolMeasurement save(long poolId, long employeeId, LocalDateTime measuredAt, PoolReadings readings);

    /** Latest by submission time, then identifier descending to break ties. */
    Optional<PoolMeasurement> findLatest(long poolId);

    /**
     * Finds the measurements an employee took.
     *
     * @param employeeId id of the employee.
     * @return the measurements, the latest first, empty if there are none.
     */
    List<PoolMeasurement> findOfEmployee(long employeeId);
}
