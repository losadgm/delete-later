package ips103.app.persistence.memory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import ips103.app.domain.entity.Schedule;
import ips103.app.domain.entity.WorkPeriod;
import ips103.app.persistence.Schedules;
import ips103.app.service.exceptions.UnexpectedException;

/**
 * In-memory implementation of the {@link Schedules} port, for running
 * the application without a database.
 */
public final class InMemorySchedules implements Schedules {
    private static final int INITIAL_VERSION = 1;

    private final Map<Long, Schedule> scheduleById = new LinkedHashMap<>();
    private final Map<Long, List<WorkPeriod>> periodsBySchedule = new LinkedHashMap<>();
    private long nextScheduleId = 1;
    private long nextPeriodId = 1;

    /** {@inheritDoc} */
    @Override
    public Schedule save(Schedule schedule) {
        schedule.setId(nextScheduleId++);
        schedule.setVersion(INITIAL_VERSION);
        scheduleById.put(schedule.getId(), copyOf(schedule));
        savePeriods(schedule);
        return schedule;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Schedule> findById(long id) {
        return Optional.ofNullable(scheduleById.get(id)).map(this::copyWithPeriods);
    }

    /** {@inheritDoc} */
    @Override
    public Schedule update(Schedule schedule) {
        Schedule stored = scheduleById.get(schedule.getId());
        if (stored == null || stored.getVersion() != schedule.getVersion())
            throw new UnexpectedException("Schedule " + schedule.getId() + " changed since it was read");
        schedule.setVersion(stored.getVersion() + 1);
        scheduleById.put(schedule.getId(), copyOf(schedule));
        savePeriods(schedule);
        return schedule;
    }

    /** Number of stored schedules. */
    public int count() {
        return scheduleById.size();
    }

    Map<Long, Schedule> snapshotSchedules() {
        return new LinkedHashMap<>(scheduleById);
    }

    Map<Long, List<WorkPeriod>> snapshotPeriods() {
        Map<Long, List<WorkPeriod>> copy = new LinkedHashMap<>();
        periodsBySchedule.forEach((scheduleId, periods) -> copy.put(scheduleId, new ArrayList<>(periods)));
        return copy;
    }

    void restore(Map<Long, Schedule> schedules, Map<Long, List<WorkPeriod>> periods) {
        scheduleById.clear();
        scheduleById.putAll(schedules);
        periodsBySchedule.clear();
        periodsBySchedule.putAll(periods);
    }

    /** Stores the work periods of the schedule in its own table. */
    private void savePeriods(Schedule schedule) {
        List<WorkPeriod> stored = new ArrayList<>();
        for (WorkPeriod period : schedule.getPeriods()) {
            period.setScheduleId(schedule.getId());
            period.setId(nextPeriodId++);
            period.setVersion(INITIAL_VERSION);
            stored.add(copyOf(period));
        }
        periodsBySchedule.put(schedule.getId(), stored);
    }

    /** Returns a schedule with its work periods attached. */
    private Schedule copyWithPeriods(Schedule schedule) {
        Schedule copy = copyOf(schedule);
        copy.setPeriods(periodsOf(schedule.getId()));
        return copy;
    }

    private List<WorkPeriod> periodsOf(long scheduleId) {
        return periodsBySchedule.getOrDefault(scheduleId, List.of()).stream()
                .map(InMemorySchedules::copyOf).toList();
    }

    private static Schedule copyOf(Schedule schedule) {
        // The work periods are stored apart, like in their own table.
        return new Schedule(schedule.getId(), schedule.getVersion(), schedule.getWorkdayType(), new ArrayList<>());
    }

    private static WorkPeriod copyOf(WorkPeriod period) {
        return new WorkPeriod(period.getId(), period.getVersion(), period.getScheduleId(), period.getDay(),
                period.getStart(), period.getEnd());
    }
}
