package ips103.app.persistence.sql.impl;

import java.sql.Connection;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.PersonalDataRequest;
import ips103.app.persistence.PersonalDataRequests;
import ips103.app.persistence.sql.impl.gateway.PersonalDataRequestGateway;

/**
 * Implementation of the {@link PersonalDataRequests} contract over the database.
 */
public final class SqlPersonalDataRequests implements PersonalDataRequests {
    private final Connection connection;
    private final PersonalDataRequestGateway requests = new PersonalDataRequestGateway();

    /**
     * Creates the repository bound to an open connection.
     *
     * @param connection open connection of the transaction in progress.
     */
    public SqlPersonalDataRequests(Connection connection) {
        assert connection != null : "connection cannot be null";
        this.connection = connection;
    }

    /** {@inheritDoc} */
    @Override
    public PersonalDataRequest save(PersonalDataRequest request) {
        requests.insert(connection, request);
        return request;
    }

    /** {@inheritDoc} */
    @Override
    public PersonalDataRequest update(PersonalDataRequest request) {
        requests.update(connection, request);
        return request;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<PersonalDataRequest> findById(long id) {
        return requests.findById(connection, id);
    }

    /** {@inheritDoc} */
    @Override
    public List<PersonalDataRequest> findPending() {
        return requests.findPending(connection);
    }

    /** {@inheritDoc} */
    @Override
    public List<PersonalDataRequest> findAll() {
        return requests.findAll(connection);
    }

    /** {@inheritDoc} */
    @Override
    public List<PersonalDataRequest> findOfPerson(long personId) {
        return requests.findOfPerson(connection, personId);
    }
}
