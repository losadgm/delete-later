package ips103.app.persistence.sql.impl;

import java.sql.Connection;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.User;
import ips103.app.domain.value.EmployeeCriteria;
import ips103.app.persistence.Users;
import ips103.app.persistence.sql.impl.gateway.UserGateway;

/**
 * Implementation of the {@link Users} contract over the database.
 */
public final class SqlUsers implements Users {
    private final Connection connection;
    private final UserGateway users = new UserGateway();

    /**
     * Creates the repository bound to an open connection.
     *
     * @param connection open connection of the transaction in progress.
     */
    public SqlUsers(Connection connection) {
        assert connection != null : "connection cannot be null";
        this.connection = connection;
    }

    /** {@inheritDoc} */
    @Override
    public List<User> findMore(EmployeeCriteria criteria, Optional<User> after, int size) {
        assert criteria != null : "the criteria cannot be null";
        assert after != null : "the user to follow cannot be null";
        long cursor = after.map(User::getId).orElse(0L);
        return users.findMore(connection, cursor, criteria.getText(), size);
    }

    /** {@inheritDoc} */
    @Override
    public Optional<User> findByPersonId(long personId) {
        return users.findByPersonId(connection, personId);
    }

    /** {@inheritDoc} */
    @Override
    public void delete(User user) {
        users.delete(connection, user);
    }
}
