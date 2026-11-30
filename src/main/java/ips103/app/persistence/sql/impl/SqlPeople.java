package ips103.app.persistence.sql.impl;

import java.sql.Connection;
import java.util.Optional;
import java.util.Set;

import ips103.app.domain.entity.Person;
import ips103.app.persistence.People;
import ips103.app.persistence.sql.impl.gateway.PersonGateway;

/**
 * Implementation of the {@link People} contract over the database.
 */
public final class SqlPeople implements People {
    private final Connection connection;
    private final PersonGateway people = new PersonGateway();

    /**
     * Creates the repository bound to an open connection.
     *
     * @param connection open connection of the transaction in progress.
     */
    public SqlPeople(Connection connection) {
        assert connection != null : "connection cannot be null";
        this.connection = connection;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Person> findById(long id) {
        return people.findById(connection, id);
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Person> findByNif(String nif) {
        return people.findByNif(connection, nif);
    }

    /** {@inheritDoc} */
    @Override
    public void update(Person person) {
        people.update(connection, person);
    }

    /** {@inheritDoc} */
    @Override
    public boolean isFindable(long personId) {
        return people.isFindable(connection, personId);
    }

    /** {@inheritDoc} */
    @Override
    public void setFindable(long personId, boolean findable) {
        people.setFindable(connection, personId, findable);
    }

    /** {@inheritDoc} */
    @Override
    public Set<Long> findNotFindable() {
        return people.findNotFindable(connection);
    }

    /** {@inheritDoc} */
    @Override
    public void anonymise(Person person) {
        people.anonymise(connection, person);
    }
}
