package ips103.app.persistence;

import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Facility;

/**
 * Access to the facilities.
 */
public interface Facilities {

    /**
     * Returns all the facilities.
     *
     * @return the facilities, empty if there are none.
     */
    List<Facility> findAll();

    /**
     * Returns the facility with the given id.
     *
     * @param id facility id.
     * @return the facility, or {@code Optional.empty()} if there is none with
     *         that id.
     */
    Optional<Facility> findById(long id);

    /** Updates the facility's team, checking its version for concurrent changes. */
    void updateTeam(Facility facility);
}
