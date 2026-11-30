package ips103.app.persistence.sql.impl;

import java.sql.Connection;
import java.util.Optional;

import ips103.app.domain.entity.Schedule;
import ips103.app.domain.entity.WorkPeriod;
import ips103.app.persistence.Schedules;
import ips103.app.persistence.sql.impl.gateway.ScheduleGateway;
import ips103.app.persistence.sql.impl.gateway.WorkPeriodGateway;

/**
 * Implementation of the {@link Schedules} contract over the database.
 */
public final class SqlSchedules implements Schedules {
    private final Connection connection;
    private final ScheduleGateway schedules = new ScheduleGateway();
    private final WorkPeriodGateway workPeriods = new WorkPeriodGateway();

    /**
     * Creates the repository bound to an open connection.
     *
     * @param connection open connection of the transaction in progress.
     */
    public SqlSchedules(Connection connection) {
        assert connection != null : "connection cannot be null";
        this.connection = connection;
    }

    /** {@inheritDoc} */
    @Override
    public Schedule save(Schedule schedule) {
        schedules.insert(connection, schedule);
        savePeriods(schedule);
        return schedule;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Schedule> findById(long id) {
        Optional<Schedule> schedule = schedules.findById(connection, id);
        schedule.ifPresent(this::attachPeriods);
        return schedule;
    }

    /** {@inheritDoc} */
    @Override
    public Schedule update(Schedule schedule) {
        schedules.update(connection, schedule);
        workPeriods.deleteBySchedule(connection, schedule.getId());
        savePeriods(schedule);
        return schedule;
    }

    /** Loads the work periods of the schedule from its own table. */
    private void attachPeriods(Schedule schedule) {
        schedule.setPeriods(workPeriods.findBySchedule(connection, schedule.getId()));
    }

    /** Stores the work periods of the schedule in its own table. */
    private void savePeriods(Schedule schedule) {
        for (WorkPeriod period : schedule.getPeriods()) {
            period.setScheduleId(schedule.getId());
            workPeriods.insert(connection, period);
        }
    }
}
