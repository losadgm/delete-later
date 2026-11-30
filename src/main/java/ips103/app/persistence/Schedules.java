package ips103.app.persistence;

import java.util.Optional;

import ips103.app.domain.entity.Schedule;

/**
 * Access to the schedules, as a whole aggregate with their work periods.
 */
public interface Schedules {

    /**
     * Saves a new schedule together with its work periods.
     *
     * @param schedule schedule to save; the assigned id and version are set on it
     *                 and on its work periods.
     * @return the saved schedule.
     */
    Schedule save(Schedule schedule);

    /**
     * Returns the schedule with the given id, with its work periods.
     *
     * @param id schedule id.
     * @return the schedule, or {@code Optional.empty()} if there is none with that
     *         id.
     */
    Optional<Schedule> findById(long id);

    /**
     * Updates a schedule and replaces its work periods.
     *
     * @param schedule schedule with the data to save (identified by id and
     *                 version), including its new work periods.
     * @return the updated schedule.
     */
    Schedule update(Schedule schedule);
}
