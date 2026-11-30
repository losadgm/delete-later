package ips103.app.persistence.sql.impl.gateway;

import java.sql.Connection;
import java.util.List;
import java.util.Optional;

import lombok.SneakyThrows;
import org.apache.commons.dbutils.QueryRunner;
import org.apache.commons.dbutils.handlers.BeanListHandler;
import org.apache.commons.dbutils.handlers.ScalarHandler;

import ips103.app.domain.entity.Member;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.utils.SqlQueries;

/**
 * Table Data Gateway of the {@code Members} table.
 *
 * <p>
 * Persists and retrieves members of the {@link Member} domain. A member is read
 * with the personal data of its person, but this gateway only writes the
 * membership: {@link PersonGateway} writes the personal data.
 */
public class MemberGateway {

    /** Initial version assigned by the database on insert. */
    private static final int INITIAL_VERSION = 1;

    private static final String SQL_INSERT = SqlQueries.get("member.insert");
    private static final String SQL_FIND_BY_ID = SqlQueries.get("member.findById");
    private static final String SQL_FIND_BY_PERSON_ID = SqlQueries.get("member.findByPersonId");
    private static final String SQL_FIND_ALL = SqlQueries.get("member.findAll");
    private static final String SQL_DEACTIVATE = SqlQueries.get("member.deactivate");

    private final QueryRunner runner = new QueryRunner();

    /**
     * Inserts the membership of a person and returns the id assigned by the
     * database.
     *
     * @param connection open transaction connection.
     * @param member     member to insert, whose person is already saved; the
     *                   generated id and version are assigned to it.
     * @return the generated id.
     * @throws PersistenceException if the insert fails or the database does not
     *                              generate an id.
     */
    @SneakyThrows
    public long insert(Connection connection, Member member) {
        assert member != null : "member cannot be null";
        assert member.getPersonId() > 0 : "the person must be saved first: " + member.getPersonId();
        // The JDBC driver decides the numeric type of the generated id, so read it as
        // Number.
        Number id = runner.insert(connection, SQL_INSERT, new ScalarHandler<Number>(), member.getPersonId(),
                member.getCategory().name(), member.isFamilyEligible());
        if (id == null)
            throw new PersistenceException("The database did not generate an id for the member");
        member.setId(id.longValue());
        member.setVersion(INITIAL_VERSION);
        // A new membership is active: the column takes its default.
        member.setActive(true);
        return id.longValue();
    }

    /**
     * Finds a member by id.
     *
     * @param connection open transaction connection.
     * @param id         member id.
     * @return the member found, or {@code Optional.empty()} if it does not exist.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public Optional<Member> findById(Connection connection, long id) {
        assert id > 0 : "member id must be positive: " + id;
        return runner.query(connection, SQL_FIND_BY_ID, new BeanListHandler<>(Member.class), id).stream()
                .findFirst();
    }

    /**
     * Finds the membership of a person.
     *
     * @param connection open transaction connection.
     * @param personId   id of the person.
     * @return the member found, or {@code Optional.empty()} if the person is not a
     *         member.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public Optional<Member> findByPersonId(Connection connection, long personId) {
        assert personId > 0 : "person id must be positive: " + personId;
        return runner.query(connection, SQL_FIND_BY_PERSON_ID, new BeanListHandler<>(Member.class), personId)
                .stream().findFirst();
    }

    /**
     * Finds every member, by surname and name.
     *
     * @param connection open transaction connection.
     * @return the members, with their personal data.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<Member> findAll(Connection connection) {
        return runner.query(connection, SQL_FIND_ALL, new BeanListHandler<>(Member.class));
    }

    /**
     * Ends the membership of a member, failing if it changed since it was read.
     *
     * @param connection open transaction connection.
     * @param member     member to end, identified by id and version; the new state
     *                   and version are assigned to it.
     * @throws PersistenceException if the member changed since it was read, or the
     *                              update fails.
     */
    @SneakyThrows
    public void deactivate(Connection connection, Member member) {
        assert member != null && member.getId() > 0 : "the member must be saved first";
        if (runner.update(connection, SQL_DEACTIVATE, member.getId(), member.getVersion()) == 0)
            throw new PersistenceException("Member " + member.getId() + " changed since it was read; leaving cancelled");
        member.setActive(false);
        member.setVersion(member.getVersion() + 1);
    }
}
