package ips103.app.persistence.sql.impl.gateway;

import java.sql.Connection;
import java.util.Optional;

import lombok.SneakyThrows;
import org.apache.commons.dbutils.QueryRunner;
import org.apache.commons.dbutils.handlers.BeanListHandler;
import org.apache.commons.dbutils.handlers.ScalarHandler;

import ips103.app.domain.entity.Schedule;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.utils.SqlQueries;

/**
 * Table Data Gateway of the {@code Schedules} table.
 */
public class ScheduleGateway {
    /** Initial version assigned by the database on insert. */
    private static final int INITIAL_VERSION = 1;

    private static final String SQL_INSERT = SqlQueries.get("schedule.insert");
    private static final String SQL_FIND_BY_ID = SqlQueries.get("schedule.findById");
    private static final String SQL_UPDATE = SqlQueries.get("schedule.update");

    private final QueryRunner runner = new QueryRunner();

    /**
     * Inserts the schedule and returns the generated id.
     *
     * @param connection open transaction connection.
     * @param schedule   schedule to insert; the generated id and version are
     *                   assigned to it.
     * @return the generated id.
     * @throws PersistenceException if the insert fails or the database does not
     *                              generate an id.
     */
    @SneakyThrows
    public long insert(Connection connection, Schedule schedule) {
        assert schedule != null : "schedule cannot be null";
        assert schedule.getWorkdayType() != null : "workdayType cannot be null";

        Number id = runner.insert(connection, SQL_INSERT, new ScalarHandler<Number>(),
                schedule.getWorkdayType().name());
        if (id == null)
            throw new PersistenceException("The database did not generate an id for the schedule");
        schedule.setId(id.longValue());
        schedule.setVersion(INITIAL_VERSION);
        return id.longValue();
    }

    /**
     * Finds a schedule by id.
     *
     * @param connection open transaction connection.
     * @param id         schedule id.
     * @return the schedule found, or {@code Optional.empty()} if it does not exist.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public Optional<Schedule> findById(Connection connection, long id) {
        assert id > 0 : "schedule id must be positive: " + id;

        return runner.query(connection, SQL_FIND_BY_ID, new BeanListHandler<>(Schedule.class), id)
                .stream().findFirst();
    }

    /**
     * Updates a schedule; fails if it changed since it was read.
     *
     * @param connection open transaction connection.
     * @param schedule   schedule with the data to save (identified by id and
     *                   version).
     * @return the number of affected rows (1 if it was updated).
     * @throws PersistenceException if the row changed since it was read, or the
     *                              update fails.
     */
    @SneakyThrows
    public int update(Connection connection, Schedule schedule) {
        assert schedule != null : "schedule cannot be null";
        assert schedule.getId() > 0 : "schedule id must be positive: " + schedule.getId();
        assert schedule.getWorkdayType() != null : "workdayType cannot be null";

        int rows = runner.update(connection, SQL_UPDATE, schedule.getWorkdayType().name(),
                schedule.getId(), schedule.getVersion());
        if (rows == 0)
            throw new PersistenceException("Schedule " + schedule.getId()
                    + " changed since it was read; update cancelled");
        schedule.setVersion(schedule.getVersion() + 1);
        return rows;
    }
}
