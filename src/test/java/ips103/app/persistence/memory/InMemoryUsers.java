package ips103.app.persistence.memory;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import ips103.app.domain.entity.Person;
import ips103.app.domain.entity.User;
import ips103.app.domain.value.EmployeeCriteria;
import ips103.app.persistence.Users;
import ips103.app.service.exceptions.UnexpectedException;

/**
 * In-memory implementation of the {@link Users} port, for running the
 * application without a database.
 */
public final class InMemoryUsers implements Users {
    private static final int INITIAL_VERSION = 1;

    private final InMemoryPeople people;
    private final Map<Long, User> byId = new LinkedHashMap<>();
    private long nextId = 1;

    /**
     * Creates the repository searching the personal data in the people.
     *
     * @param people store of the people the accounts belong to.
     */
    InMemoryUsers(InMemoryPeople people) {
        this.people = people;
    }

    /**
     * Stores a user; the assigned id and version are set on it.
     *
     * @param user user to store.
     * @return the stored user.
     */
    public User save(User user) {
        user.setId(nextId++);
        user.setVersion(INITIAL_VERSION);
        byId.put(user.getId(), user);
        return user;
    }

    /** {@inheritDoc} */
    @Override
    public List<User> findMore(EmployeeCriteria criteria, Optional<User> after, int size) {
        assert criteria != null : "the criteria cannot be null";
        assert after != null : "the user to follow cannot be null";
        assert size > 0 : "the size must be positive: " + size;

        long cursor = after.map(User::getId).orElse(0L);
        String text = criteria.getText().trim().toLowerCase(Locale.ROOT);
        return byId.values().stream()
                .filter(user -> user.getId() > cursor)
                .filter(user -> matchesText(user, text))
                .sorted(Comparator.comparingLong(User::getId))
                .limit(size)
                .toList();
    }

    @Override
    public Optional<User> findByPersonId(long personId) {
        return byId.values().stream().filter(user -> user.getPersonId() == personId).findFirst();
    }

    @Override
    public void delete(User user) {
        User stored = byId.get(user.getId());
        if (stored == null || stored.getVersion() != user.getVersion())
            throw new UnexpectedException("User " + user.getId() + " changed since it was read");
        byId.remove(user.getId());
    }

    Map<Long, User> snapshot() {
        return new LinkedHashMap<>(byId);
    }

    void restore(Map<Long, User> state) {
        byId.clear();
        byId.putAll(state);
    }

    private boolean matchesText(User user, String text) {
        if (text.isEmpty())
            return true;
        return contains(user.getUsername(), text)
                || people.find(user.getPersonId()).map(person -> contains(person, text)).orElse(false);
    }

    private static boolean contains(Person person, String text) {
        return contains(person.getNif(), text) || contains(person.getName(), text)
                || contains(person.getSurname(), text) || contains(person.getEmail(), text);
    }

    private static boolean contains(String value, String text) {
        return value.toLowerCase(Locale.ROOT).contains(text);
    }
}
