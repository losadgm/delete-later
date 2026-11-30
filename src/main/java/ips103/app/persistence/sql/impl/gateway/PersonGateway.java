package ips103.app.persistence.sql.impl.gateway;

import java.sql.Connection;
import java.util.Optional;
import java.util.Set;

import lombok.SneakyThrows;
import org.apache.commons.dbutils.QueryRunner;
import org.apache.commons.dbutils.handlers.BeanListHandler;
import org.apache.commons.dbutils.handlers.ColumnListHandler;
import org.apache.commons.dbutils.handlers.ScalarHandler;

import ips103.app.domain.entity.Person;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.utils.SqlQueries;

/**
 * Table Data Gateway of the {@code People} table.
 *
 * <p>
 * Persists the personal data of the {@link Person} domain, which the roles of a
 * person (employee, member) share.
 */
public class PersonGateway {

    /** Initial version assigned by the database on insert. */
    private static final int INITIAL_VERSION = 1;

    private static final String SQL_INSERT = SqlQueries.get("person.insert");
    private static final String SQL_UPDATE = SqlQueries.get("person.update");
    private static final String SQL_FIND_BY_NIF = SqlQueries.get("person.findByNif");
    private static final String SQL_FIND_BY_ID = SqlQueries.get("person.findById");
    private static final String SQL_ANONYMISE = SqlQueries.get("person.anonymise");
    private static final String SQL_IS_FINDABLE = SqlQueries.get("person.isFindable");
    private static final String SQL_SET_FINDABLE = SqlQueries.get("person.setFindable");
    private static final String SQL_FIND_NOT_FINDABLE = SqlQueries.get("person.findNotFindable");

    private final QueryRunner runner = new QueryRunner();

    /**
     * Inserts a person and returns the id assigned by the database.
     *
     * @param connection open transaction connection.
     * @param person     person to insert; the generated id and version are
     *                   assigned to it.
     * @return the generated id.
     * @throws PersistenceException if the insert fails or the database does not
     *                              generate an id.
     */
    @SneakyThrows
    public long insert(Connection connection, Person person) {
        check(person);
        // The JDBC driver decides the numeric type of the generated id, so read it as
        // Number.
        Number id = runner.insert(connection, SQL_INSERT, new ScalarHandler<Number>(), person.getNif(),
                person.getName(), person.getSurname(), person.getEmail(), person.getAddressLine1(),
                person.getAddressLine2());
        if (id == null)
            throw new PersistenceException("The database did not generate an id for the person");
        person.setId(id.longValue());
        person.setVersion(INITIAL_VERSION);
        return id.longValue();
    }

    /**
     * Updates the personal data of a person; fails if they changed since they were
     * read, so that change is not lost.
     *
     * @param connection open transaction connection.
     * @param person     person with the data to save (identified by id and
     *                   version); the new version is assigned to it.
     * @return the number of affected rows (1 if it was updated).
     * @throws PersistenceException if the row changed since it was read, or the
     *                              update fails.
     */
    @SneakyThrows
    public int update(Connection connection, Person person) {
        check(person);
        assert person.getId() > 0 : "person id must be positive: " + person.getId();

        int rows = runner.update(connection, SQL_UPDATE, person.getNif(), person.getName(), person.getSurname(),
                person.getEmail(), person.getAddressLine1(), person.getAddressLine2(), person.getId(),
                person.getVersion());
        if (rows == 0)
            throw new PersistenceException("Person " + person.getId()
                    + " changed since it was read; update cancelled");
        person.setVersion(person.getVersion() + 1);
        return rows;
    }

    /**
     * Saves the personal data of a person identified by the nif: inserts a new
     * person, or updates the one that already has that nif, so a role can be
     * given to a person who already holds another one.
     *
     * @param connection open transaction connection.
     * @param person     person to save; the id and version it is stored with are
     *                   assigned to it.
     * @return the id of the person.
     * @throws PersistenceException if the insert or the update fails.
     */
    public long save(Connection connection, Person person) {
        check(person);
        Optional<Person> existing = findByNif(connection, person.getNif());
        if (existing.isEmpty())
            return insert(connection, person);
        person.setId(existing.get().getId());
        person.setVersion(existing.get().getVersion());
        update(connection, person);
        return person.getId();
    }

    /**
     * Finds a person by nif.
     *
     * @param connection open transaction connection.
     * @param nif        identity document of the person.
     * @return the person found, or {@code Optional.empty()} if it does not exist.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public Optional<Person> findByNif(Connection connection, String nif) {
        assert nif != null && !nif.isBlank() : "nif cannot be blank";
        return runner.query(connection, SQL_FIND_BY_NIF, new BeanListHandler<>(Person.class), nif).stream()
                .findFirst();
    }

    /** Checks the preconditions of the person to insert or update. */
    /**
     * Finds a person by their id.
     *
     * @param connection open transaction connection.
     * @param id         id of the person.
     * @return the person, or {@code Optional.empty()} if there is none.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public Optional<Person> findById(Connection connection, long id) {
        assert id > 0 : "person id must be positive: " + id;
        return runner.query(connection, SQL_FIND_BY_ID, new BeanListHandler<>(Person.class), id).stream()
                .findFirst();
    }

    /**
     * Erases the personal data of a person in place, failing if they changed since
     * they were read.
     *
     * @param connection open transaction connection.
     * @param person     person to erase, identified by id and version; the data and
     *                   the version stored are assigned to it.
     * @throws PersistenceException if the person changed since they were read, or
     *                              the update fails.
     */
    @SneakyThrows
    public void anonymise(Connection connection, Person person) {
        assert person != null && person.getId() > 0 : "the person must be saved first";

        if (runner.update(connection, SQL_ANONYMISE, Person.erasedNif(person.getId()), person.getId(),
                person.getVersion()) == 0)
            throw new PersistenceException("Person " + person.getId() + " changed since it was read; erasure cancelled");
        person.erase();
        person.setVersion(person.getVersion() + 1);
    }

    private static void check(Person person) {
        assert person != null : "person cannot be null";
        assert !person.getNif().isBlank() : "nif cannot be blank";
        assert !person.getName().isBlank() : "name cannot be blank";
        assert !person.getSurname().isBlank() : "surname cannot be blank";
        assert !person.getEmail().isBlank() : "email cannot be blank";
        assert !person.getAddressLine1().isBlank() : "the first line of the address cannot be blank";
    }

    /**
     * Tells whether other members may find a person.
     *
     * @param connection open transaction connection.
     * @param personId   id of the person.
     * @return {@code false} once the person objects to being found.
     * @throws PersistenceException if there is no such person or the query fails.
     */
    @SneakyThrows
    public boolean isFindable(Connection connection, long personId) {
        assert personId > 0 : "person id must be positive: " + personId;
        Number findable = runner.query(connection, SQL_IS_FINDABLE, new ScalarHandler<Number>(), personId);
        if (findable == null)
            throw new PersistenceException("There is no person " + personId);
        return findable.intValue() == 1;
    }

    /**
     * Lets other members find a person, or stops them.
     *
     * @param connection open transaction connection.
     * @param personId   id of the person.
     * @param findable   whether they may find them.
     * @throws PersistenceException if there is no such person or the update fails.
     */
    @SneakyThrows
    public void setFindable(Connection connection, long personId, boolean findable) {
        assert personId > 0 : "person id must be positive: " + personId;
        if (runner.update(connection, SQL_SET_FINDABLE, findable ? 1 : 0, personId) == 0)
            throw new PersistenceException("There is no person " + personId);
    }

    /**
     * Finds the people who object to being found.
     *
     * @param connection open transaction connection.
     * @return their ids, empty if there are none.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public Set<Long> findNotFindable(Connection connection) {
        return Set.copyOf(runner.query(connection, SQL_FIND_NOT_FINDABLE, new ColumnListHandler<Number>("id"))
                .stream().map(Number::longValue).toList());
    }
}
