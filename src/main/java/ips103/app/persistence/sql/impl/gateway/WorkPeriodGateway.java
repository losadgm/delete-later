package ips103.app.persistence.sql.impl.gateway;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalTime;
import java.util.List;

import lombok.SneakyThrows;
import org.apache.commons.dbutils.BasicRowProcessor;
import org.apache.commons.dbutils.BeanProcessor;
import org.apache.commons.dbutils.QueryRunner;
import org.apache.commons.dbutils.RowProcessor;
import org.apache.commons.dbutils.handlers.BeanListHandler;
import org.apache.commons.dbutils.handlers.ScalarHandler;

import ips103.app.domain.entity.WorkPeriod;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.utils.SqlQueries;

/**
 * Table Data Gateway of the {@code WorkPeriods} table.
 */
public class WorkPeriodGateway {
    /** Initial version assigned by the database on insert. */
    private static final int INITIAL_VERSION = 1;

    /**
     * Maps rows with the time columns parsed, which the default processor cannot.
     */
    private static final RowProcessor ROW_PROCESSOR = new BasicRowProcessor(new LocalTimeProcessor());

    private static final String SQL_INSERT = SqlQueries.get("workPeriod.insert");
    private static final String SQL_FIND_BY_SCHEDULE = SqlQueries.get("workPeriod.findBySchedule");
    private static final String SQL_DELETE_BY_SCHEDULE = SqlQueries.get("workPeriod.deleteBySchedule");

    private final QueryRunner runner = new QueryRunner();

    /**
     * Inserts a work period and assigns it the generated id and version.
     *
     * @param connection open transaction connection.
     * @param period     work period to insert, with its schedule id already set.
     * @return the generated id.
     * @throws PersistenceException if the insert fails or the database does not
     *                              generate an id.
     */
    @SneakyThrows
    public long insert(Connection connection, WorkPeriod period) {
        assert period != null : "work period cannot be null";

        Number id = runner.insert(connection, SQL_INSERT, new ScalarHandler<Number>(), period.getScheduleId(),
                period.getDay().name(), period.getStart().toString(), period.getEnd().toString());
        if (id == null)
            throw new PersistenceException("The database did not generate an id for the work period");
        period.setId(id.longValue());
        period.setVersion(INITIAL_VERSION);
        return id.longValue();
    }

    /**
     * Finds the work periods of a schedule.
     *
     * @param connection open transaction connection.
     * @param scheduleId schedule id.
     * @return the work periods of the schedule, empty if it has none.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<WorkPeriod> findBySchedule(Connection connection, long scheduleId) {
        assert scheduleId > 0 : "schedule id must be positive: " + scheduleId;

        return runner.query(connection, SQL_FIND_BY_SCHEDULE,
                new BeanListHandler<>(WorkPeriod.class, ROW_PROCESSOR), scheduleId);
    }

    /**
     * Deletes the work periods of a schedule.
     *
     * @param connection open transaction connection.
     * @param scheduleId schedule id.
     * @return the number of deleted rows.
     * @throws PersistenceException if the delete fails.
     */
    @SneakyThrows
    public int deleteBySchedule(Connection connection, long scheduleId) {
        assert scheduleId > 0 : "schedule id must be positive: " + scheduleId;

        return runner.update(connection, SQL_DELETE_BY_SCHEDULE, scheduleId);
    }

    /** Converts the text column that stores a time into {@link LocalTime}. */
    private static final class LocalTimeProcessor extends BeanProcessor {
        @Override
        protected Object processColumn(ResultSet rs, int index, Class<?> propertyType) throws SQLException {
            if (propertyType.equals(LocalTime.class)) {
                String text = rs.getString(index);
                return text == null ? null : LocalTime.parse(text);
            }
            return super.processColumn(rs, index, propertyType);
        }
    }
}
