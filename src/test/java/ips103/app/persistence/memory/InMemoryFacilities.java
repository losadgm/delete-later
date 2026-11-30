package ips103.app.persistence.memory;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import ips103.app.domain.entity.Facility;
import ips103.app.persistence.Facilities;
import ips103.app.persistence.exceptions.PersistenceException;

/**
 * In-memory implementation of the {@link Facilities} port, for running the
 * application without a database.
 */
public final class InMemoryFacilities implements Facilities {
    private final Map<Long, Facility> byId = new LinkedHashMap<>();
    private long nextId = 1;

    /** {@inheritDoc} */
    @Override
    public List<Facility> findAll() {
        return byId.values().stream().map(InMemoryFacilities::copyOf).toList();
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Facility> findById(long id) {
        return Optional.ofNullable(byId.get(id)).map(InMemoryFacilities::copyOf);
    }

    @Override
    public void updateTeam(Facility facility) {
        Facility stored = byId.get(facility.getId());
        if (stored == null || stored.getVersion() != facility.getVersion())
            throw new PersistenceException("Facility changed since it was read");
        facility.setVersion(facility.getVersion() + 1);
        byId.put(facility.getId(), copyOf(facility));
    }

    /**
     * Adds a facility directly; there is no {@code save} in the contract yet
     * (facilities are not created by the application), so tests use this to set
     * up the data they need.
     *
     * @param facility facility to add; its id and version are assigned to it.
     * @return the added facility.
     */
    public Facility add(Facility facility) {
        facility.setId(nextId++);
        facility.setVersion(1);
        byId.put(facility.getId(), copyOf(facility));
        return facility;
    }

    Map<Long, Facility> snapshot() {
        return new LinkedHashMap<>(byId);
    }

    void restore(Map<Long, Facility> state) {
        byId.clear();
        byId.putAll(state);
    }

    private static Facility copyOf(Facility facility) {
        return new Facility(facility.getId(), facility.getVersion(), facility.getName(), facility.getWorkTeamId(),
                facility.getCapacity(), facility.getCode(), facility.getType());
    }

}
