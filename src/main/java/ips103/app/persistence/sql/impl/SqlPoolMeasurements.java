package ips103.app.persistence.sql.impl;

import lombok.SneakyThrows;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.apache.commons.dbutils.QueryRunner;
import org.apache.commons.dbutils.handlers.ScalarHandler;

import ips103.app.domain.entity.PoolMeasurement;
import ips103.app.domain.value.PoolReadings;
import ips103.app.persistence.PoolMeasurements;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.utils.SqlQueries;

/** SQLite adapter. Decimal text preserves the exact manually entered values. */
public final class SqlPoolMeasurements implements PoolMeasurements {
    private final Connection connection;
    private final QueryRunner runner = new QueryRunner();

    public SqlPoolMeasurements(Connection connection) {
        this.connection = connection;
    }

    @Override
    public PoolMeasurement save(long poolId, long employeeId, LocalDateTime measuredAt, PoolReadings readings) {
        try {
            runner.update(connection, SqlQueries.get("poolMeasurement.insert"), poolId, employeeId,
                    measuredAt.toString(), readings.ph().toString(), readings.freeChlorine().toString(),
                    readings.alkalinity().toString(), readings.cyanuricAcid().toString(),
                    readings.calciumHardness().toString());
            Number id = runner.query(connection, "select last_insert_rowid()", new ScalarHandler<Number>());
            return new PoolMeasurement(id.longValue(), poolId, employeeId, measuredAt, readings);
        } catch (SQLException error) {
            throw new PersistenceException("Cannot save pool measurement", error);
        }
    }

    @Override
    public Optional<PoolMeasurement> findLatest(long poolId) {
        try {
            return runner.query(connection, SqlQueries.get("poolMeasurement.findLatest"),
                    result -> result.next() ? Optional.of(measurement(result)) : Optional.empty(), poolId);
        } catch (SQLException error) {
            throw new PersistenceException("Cannot read pool measurement", error);
        }
    }

    @Override
    @SneakyThrows
    public List<PoolMeasurement> findOfEmployee(long employeeId) {
        return runner.query(connection, SqlQueries.get("poolMeasurement.findOfEmployee"), result -> {
            List<PoolMeasurement> found = new ArrayList<>();
            while (result.next())
                found.add(measurement(result));
            return found;
        }, employeeId);
    }

    private static PoolMeasurement measurement(ResultSet result) throws SQLException {
        PoolReadings readings = new PoolReadings(
                new java.math.BigDecimal(result.getString("ph")),
                new java.math.BigDecimal(result.getString("freeChlorine")),
                new java.math.BigDecimal(result.getString("alkalinity")),
                new java.math.BigDecimal(result.getString("cyanuricAcid")),
                new java.math.BigDecimal(result.getString("calciumHardness")));
        return new PoolMeasurement(result.getLong("id"), result.getLong("poolId"),
                result.getLong("employeeId"), LocalDateTime.parse(result.getString("measuredAt")), readings);
    }
}
