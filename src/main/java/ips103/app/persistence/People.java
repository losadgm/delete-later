package ips103.app.persistence;

import java.util.Optional;
import java.util.Set;

import ips103.app.domain.entity.Person;
import ips103.app.persistence.exceptions.PersistenceException;

/**
 * Contract of the people: the personal data of each one, kept once whatever roles
 * they hold.
 */
public interface People {

    /**
     * Finds a person by their id.
     *
     * @param id id of the person.
     * @return the person, or {@code Optional.empty()} if there is none.
     */
    Optional<Person> findById(long id);

    /**
     * Finds a person by their NIF.
     *
     * @param nif NIF of the person.
     * @return the person, or {@code Optional.empty()} if there is none.
     */
    Optional<Person> findByNif(String nif);

    /**
     * Updates the personal data of a person, failing if they changed since they
     * were read.
     *
     * @param person person with the data to save, identified by id and version;
     *               the new version is assigned to it.
     * @throws PersistenceException if the person changed since they were read.
     */
    void update(Person person);

    /**
     * Tells whether other members may find a person and add them to a booking.
     *
     * @param personId id of the person.
     * @return {@code false} once the person objects to being found.
     * @throws PersistenceException if there is no such person.
     */
    boolean isFindable(long personId);

    /**
     * Lets other members find a person, or stops them.
     *
     * @param personId id of the person.
     * @param findable whether they may find them.
     * @throws PersistenceException if there is no such person.
     */
    void setFindable(long personId, boolean findable);

    /**
     * Finds the people who object to being found.
     *
     * @return their ids, empty if there are none.
     */
    Set<Long> findNotFindable();

    /**
     * Erases the personal data of a person in place: the person stays, so whatever
     * points at them holds, with a NIF that says nothing and every other field
     * empty.
     *
     * @param person person to erase, identified by id and version; the data and
     *               the version stored are assigned to it.
     */
    void anonymise(Person person);
}
