package ips103.app.persistence;

import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.WorkTeam;

/** Access to work teams inside a transaction. */
public interface WorkTeams {
    /** @return whether a team already has the supplied name, ignoring case. */
    boolean nameExists(String name);

    /** Stores a team and returns its generated id. */
    long create(String name);

    /** @return the team with that id, empty if there is none. */
    Optional<WorkTeam> findById(long id);

    /** @return every team, sorted by name. */
    List<WorkTeam> findAll();
}
