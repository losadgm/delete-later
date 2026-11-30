package ips103.app.domain.entity;

import java.time.LocalDateTime;

import ips103.app.domain.value.PoolReadings;

/** Immutable, append-only record of a pool measurement made by an employee. */
public record PoolMeasurement(long id, long poolId, long employeeId,
        LocalDateTime measuredAt, PoolReadings readings) {
}
