package ips103.app.persistence.sql.impl.gateway;

import java.sql.Connection;
import java.util.List;
import java.util.Optional;

import lombok.SneakyThrows;
import org.apache.commons.dbutils.QueryRunner;
import org.apache.commons.dbutils.handlers.BeanListHandler;

import ips103.app.domain.entity.User;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.utils.SqlQueries;

/**
 * Table Data Gateway of the {@code Users} table.
 */
public class UserGateway {
    private static final String SQL_FIND_MORE = SqlQueries.get("user.findMore");
    private static final String SQL_FIND_BY_PERSON_ID = SqlQueries.get("user.findByPersonId");
    private static final String SQL_DELETE = SqlQueries.get("user.delete");

    private final QueryRunner runner = new QueryRunner();

    /**
     * Finds the users that follow the given cursor, with the text searched in
     * the data of their employee.
     *
     * @param connection open transaction connection.
     * @param cursor     id of the last user already read; zero starts at the first
     *                   one.
     * @param text       text searched in the nif, name, surname and email of the
     *                   employee; empty means no search.
     * @param size       maximum number of users to return.
     * @return the users found, ordered by id; empty when there is none left.
     * @throws ips103.app.persistence.exceptions.PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<User> findMore(Connection connection, long cursor, String text, int size) {
        assert cursor >= 0 : "the cursor cannot be negative: " + cursor;
        assert text != null : "the text cannot be null";
        assert size > 0 : "the size must be positive: " + size;

        String searched = text.trim();
        String pattern = "%" + searched + "%";
        return runner.query(connection, SQL_FIND_MORE, new BeanListHandler<>(User.class),
                cursor, searched, pattern, pattern, pattern, pattern, pattern, size);
    }

    /**
     * Finds the account of a person.
     *
     * @param connection open transaction connection.
     * @param personId   person the account belongs to.
     * @return the account, or {@code Optional.empty()} if the person has none.
     * @throws ips103.app.persistence.exceptions.PersistenceException if the query fails.
     */
    @SneakyThrows
    public Optional<User> findByPersonId(Connection connection, long personId) {
        assert personId > 0 : "person id must be positive: " + personId;
        return runner.query(connection, SQL_FIND_BY_PERSON_ID, new BeanListHandler<>(User.class), personId).stream()
                .findFirst();
    }

    /**
     * Deletes an account, failing if it changed since it was read.
     *
     * @param connection open transaction connection.
     * @param user       account to delete, identified by id and version.
     * @throws ips103.app.persistence.exceptions.PersistenceException if the account
     *         changed since it was read, or the delete fails.
     */
    @SneakyThrows
    public void delete(Connection connection, User user) {
        assert user != null && user.getId() > 0 : "the user must be saved first";
        if (runner.update(connection, SQL_DELETE, user.getId(), user.getVersion()) == 0)
            throw new PersistenceException("User " + user.getId() + " changed since it was read; delete cancelled");
    }
}
