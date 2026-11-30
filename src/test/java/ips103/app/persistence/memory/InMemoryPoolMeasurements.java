package ips103.app.persistence.memory;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import ips103.app.domain.entity.PoolMeasurement;
import ips103.app.domain.value.PoolReadings;
import ips103.app.persistence.PoolMeasurements;

/** Immutable values allow shallow copies for transaction rollback. */
public final class InMemoryPoolMeasurements implements PoolMeasurements {
    private final Map<Long, PoolMeasurement> measurements = new LinkedHashMap<>();

    @Override
    public PoolMeasurement save(long poolId, long employeeId, LocalDateTime measuredAt, PoolReadings readings) {
        long id = measurements.keySet().stream().mapToLong(Long::longValue).max().orElse(0) + 1;
        PoolMeasurement measurement = new PoolMeasurement(id, poolId, employeeId, measuredAt, readings);
        measurements.put(id, measurement);
        return measurement;
    }

    @Override
    public Optional<PoolMeasurement> findLatest(long poolId) {
        return measurements.values().stream().filter(measurement -> measurement.poolId() == poolId)
                .max(Comparator.comparing(PoolMeasurement::measuredAt).thenComparingLong(PoolMeasurement::id));
    }

    @Override
    public List<PoolMeasurement> findOfEmployee(long employeeId) {
        return measurements.values().stream().filter(measurement -> measurement.employeeId() == employeeId)
                .sorted(Comparator.comparing(PoolMeasurement::measuredAt).thenComparingLong(PoolMeasurement::id)
                        .reversed())
                .toList();
    }

    Map<Long, PoolMeasurement> snapshot() {
        return new LinkedHashMap<>(measurements);
    }

    void restore(Map<Long, PoolMeasurement> snapshot) {
        measurements.clear();
        measurements.putAll(snapshot);
    }
}
