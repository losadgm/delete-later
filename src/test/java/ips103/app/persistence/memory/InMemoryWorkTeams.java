package ips103.app.persistence.memory;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import ips103.app.domain.entity.WorkTeam;
import ips103.app.persistence.WorkTeams;

/** In-memory team storage, included in transaction snapshots. */
public final class InMemoryWorkTeams implements WorkTeams {
    private final Map<Long, String> teams = new LinkedHashMap<>();

    @Override
    public boolean nameExists(String name) {
        return teams.values().stream().anyMatch(name::equalsIgnoreCase);
    }

    @Override
    public long create(String name) {
        long id = teams.keySet().stream().mapToLong(Long::longValue).max().orElse(0) + 1;
        teams.put(id, name);
        return id;
    }

    @Override
    public Optional<WorkTeam> findById(long id) {
        return Optional.ofNullable(teams.get(id)).map(name -> new WorkTeam(id, 1, name));
    }

    Map<Long, String> snapshot() {
        return new LinkedHashMap<>(teams);
    }

    void restore(Map<Long, String> state) {
        teams.clear();
        teams.putAll(state);
    }

    /** {@inheritDoc} */
    @Override
    public List<WorkTeam> findAll() {
        return teams.entrySet().stream()
                .map(entry -> new WorkTeam(entry.getKey(), 1, entry.getValue()))
                .sorted(java.util.Comparator.comparing(WorkTeam::getName))
                .toList();
    }
}
