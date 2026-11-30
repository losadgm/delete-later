package ips103.app.persistence.memory;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import ips103.app.domain.entity.Person;
import ips103.app.persistence.People;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.service.exceptions.UnexpectedException;

/**
 * In-memory store of the people, shared by the roles a person holds (employee,
 * member), as the People table is in the database.
 */
public final class InMemoryPeople implements People {
    private static final int INITIAL_VERSION = 1;

    private final Map<Long, Person> byId = new LinkedHashMap<>();
    private final Set<Long> notFindable = new HashSet<>();
    private long nextId = 1;

    /**
     * Saves the personal data of a person identified by the nif: a new person, or
     * the one that already has that nif.
     *
     * @param person person to save; the id and version it is stored with are
     *               assigned to it.
     */
    void save(Person person) {
        Optional<Person> existing = byId.values().stream()
                .filter(stored -> stored.getNif().equals(person.getNif())).findFirst();
        if (existing.isPresent()) {
            person.setId(existing.get().getId());
            person.setVersion(existing.get().getVersion() + 1);
        } else {
            person.setId(nextId++);
            person.setVersion(INITIAL_VERSION);
        }
        byId.put(person.getId(), copyOf(person));
    }

    /** {@inheritDoc} */
    @Override
    public void update(Person person) {
        Person stored = byId.get(person.getId());
        if (stored == null || stored.getVersion() != person.getVersion())
            throw new PersistenceException("Person " + person.getId() + " changed since it was read");
        person.setVersion(stored.getVersion() + 1);
        byId.put(person.getId(), copyOf(person));
    }

    /**
     * Returns a stored person.
     *
     * @param id id of the person.
     * @return a copy of the person.
     */
    Person get(long id) {
        Person stored = byId.get(id);
        if (stored == null)
            throw new UnexpectedException("There is no person " + id);
        return copyOf(stored);
    }

    /**
     * Returns a person, if it is stored.
     *
     * @param id id of the person.
     * @return a copy of the person, or {@code Optional.empty()} if there is none.
     */
    Optional<Person> find(long id) {
        return Optional.ofNullable(byId.get(id)).map(InMemoryPeople::copyOf);
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Person> findById(long id) {
        return find(id);
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Person> findByNif(String nif) {
        return byId.values().stream().filter(stored -> stored.getNif().equals(nif)).findFirst()
                .map(InMemoryPeople::copyOf);
    }

    /** {@inheritDoc} */
    @Override
    public void anonymise(Person person) {
        Person stored = byId.get(person.getId());
        if (stored == null || stored.getVersion() != person.getVersion())
            throw new UnexpectedException("Person " + person.getId() + " changed since it was read");
        person.erase();
        person.setVersion(stored.getVersion() + 1);
        byId.put(person.getId(), copyOf(person));
    }

    Snapshot snapshot() {
        return new Snapshot(new LinkedHashMap<>(byId), Set.copyOf(notFindable));
    }

    void restore(Snapshot state) {
        byId.clear();
        byId.putAll(state.byId());
        notFindable.clear();
        notFindable.addAll(state.notFindable());
    }

    /** {@inheritDoc} */
    @Override
    public boolean isFindable(long personId) {
        get(personId);
        return !notFindable.contains(personId);
    }

    /** {@inheritDoc} */
    @Override
    public void setFindable(long personId, boolean findable) {
        get(personId);
        if (findable)
            notFindable.remove(personId);
        else
            notFindable.add(personId);
    }

    /** {@inheritDoc} */
    @Override
    public Set<Long> findNotFindable() {
        return Set.copyOf(notFindable);
    }

    /**
     * Copy of the people, to restore them when a transaction fails.
     *
     * @param byId        people by id.
     * @param notFindable ids of those who object to being found.
     */
    record Snapshot(Map<Long, Person> byId, Set<Long> notFindable) {
    }

    private static Person copyOf(Person person) {
        return new Person(person.getId(), person.getVersion(), person.getNif(), person.getName(),
                person.getSurname(), person.getEmail(), person.getAddressLine1(), person.getAddressLine2());
    }
}
