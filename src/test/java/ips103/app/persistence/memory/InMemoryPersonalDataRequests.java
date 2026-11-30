package ips103.app.persistence.memory;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import ips103.app.domain.entity.PersonalDataRequest;
import ips103.app.persistence.PersonalDataRequests;
import ips103.app.persistence.exceptions.PersistenceException;

/**
 * In-memory implementation of the {@link PersonalDataRequests} port, for running
 * the application without a database.
 */
public final class InMemoryPersonalDataRequests implements PersonalDataRequests {
    private static final int INITIAL_VERSION = 1;

    private final Map<Long, PersonalDataRequest> byId = new LinkedHashMap<>();
    private long nextId = 1;

    /** {@inheritDoc} */
    @Override
    public PersonalDataRequest save(PersonalDataRequest request) {
        request.setId(nextId++);
        request.setVersion(INITIAL_VERSION);
        byId.put(request.getId(), copyOf(request));
        return request;
    }

    /** {@inheritDoc} */
    @Override
    public PersonalDataRequest update(PersonalDataRequest request) {
        PersonalDataRequest stored = byId.get(request.getId());
        if (stored == null || stored.getVersion() != request.getVersion())
            throw new PersistenceException("Request " + request.getId() + " changed since it was read");
        request.setVersion(stored.getVersion() + 1);
        byId.put(request.getId(), copyOf(request));
        return request;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<PersonalDataRequest> findById(long id) {
        return Optional.ofNullable(byId.get(id)).map(InMemoryPersonalDataRequests::copyOf);
    }

    /** {@inheritDoc} */
    @Override
    public List<PersonalDataRequest> findPending() {
        return byId.values().stream().filter(PersonalDataRequest::isPending)
                .sorted(Comparator.comparing(PersonalDataRequest::getRequestedAt)
                        .thenComparingLong(PersonalDataRequest::getId))
                .map(InMemoryPersonalDataRequests::copyOf).toList();
    }

    /** {@inheritDoc} */
    @Override
    public List<PersonalDataRequest> findAll() {
        return byId.values().stream()
                .sorted(Comparator.comparing(PersonalDataRequest::getRequestedAt)
                        .thenComparingLong(PersonalDataRequest::getId).reversed())
                .map(InMemoryPersonalDataRequests::copyOf).toList();
    }

    /** {@inheritDoc} */
    @Override
    public List<PersonalDataRequest> findOfPerson(long personId) {
        return byId.values().stream().filter(request -> request.getPersonId() == personId)
                .sorted(Comparator.comparing(PersonalDataRequest::getRequestedAt)
                        .thenComparingLong(PersonalDataRequest::getId).reversed())
                .map(InMemoryPersonalDataRequests::copyOf).toList();
    }

    Map<Long, PersonalDataRequest> snapshot() {
        return new LinkedHashMap<>(byId);
    }

    void restore(Map<Long, PersonalDataRequest> state) {
        byId.clear();
        byId.putAll(state);
    }

    private static PersonalDataRequest copyOf(PersonalDataRequest request) {
        return new PersonalDataRequest(request.getId(), request.getVersion(), request.getPersonId(),
                request.getKind(), request.getActedBy(), request.getRequestedAt(), request.getStatus(),
                request.getDetail(), request.getResolvedBy(), request.getResolvedAt());
    }
}
