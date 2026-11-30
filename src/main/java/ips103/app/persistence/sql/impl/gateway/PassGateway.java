package ips103.app.persistence.sql.impl.gateway;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.apache.commons.dbutils.QueryRunner;
import org.apache.commons.dbutils.ResultSetHandler;
import org.apache.commons.dbutils.handlers.ScalarHandler;

import ips103.app.domain.entity.Pass;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.utils.SqlQueries;
import lombok.SneakyThrows;

/**
 * Table Data Gateway of the {@code Passes} table.
 */
public class PassGateway {
    private static final int INITIAL_VERSION = 1;

    private static final String SQL_INSERT = SqlQueries.get("pass.insert");
    private static final String SQL_FIND_BY_ID = SqlQueries.get("pass.findById");
    private static final String SQL_FIND_WITH_USES_OF = SqlQueries.get("pass.findWithUsesOf");
    private static final String SQL_FIND_PURCHASED_BETWEEN = SqlQueries.get("pass.findPurchasedBetween");
    private static final String SQL_USES_LEFT_OF = SqlQueries.get("pass.usesLeftOf");
    private static final String SQL_UPDATE = SqlQueries.get("pass.update");

    private final QueryRunner runner = new QueryRunner();

    /**
     * Inserts a pass.
     *
     * @param connection open transaction connection.
     * @param pass       pass to insert; its id and version are assigned to it.
     * @return the generated id.
     * @throws PersistenceException if the insert fails.
     */
    @SneakyThrows
    public long insert(Connection connection, Pass pass) {
        assert pass != null : "the pass cannot be null";
        Number id = runner.insert(connection, SQL_INSERT, new ScalarHandler<Number>(), pass.getMemberId(),
                pass.getUsesBought(), pass.getUsesLeft(), pass.getPurchasedOn().toString(), pass.getPurchaseId(), pass.getPaidCents(),
                pass.getFacilityId());
        if (id == null)
            throw new PersistenceException("The database did not generate an id for the pass");
        pass.setId(id.longValue());
        pass.setVersion(INITIAL_VERSION);
        return id.longValue();
    }

    /**
     * Finds a pass by id.
     *
     * @param connection open transaction connection.
     * @param id         id of the pass.
     * @return the pass, or {@code Optional.empty()} if there is none.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public Optional<Pass> findById(Connection connection, long id) {
        return runner.query(connection, SQL_FIND_BY_ID, rows(), id).stream().findFirst();
    }

    /**
     * Finds the passes of a member that have a use left, oldest first.
     *
     * @param connection open transaction connection.
     * @param memberId   id of the member.
     * @return the passes with uses left.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<Pass> findWithUsesOf(Connection connection, long memberId) {
        return runner.query(connection, SQL_FIND_WITH_USES_OF, rows(), memberId);
    }

    /**
     * Finds the passes bought within some days.
     *
     * @param connection open transaction connection.
     * @param from       first day, included.
     * @param to         last day, included.
     * @return the passes, by day bought.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<Pass> findPurchasedBetween(Connection connection, LocalDate from, LocalDate to) {
        assert from != null && to != null : "the days cannot be null";
        return runner.query(connection, SQL_FIND_PURCHASED_BETWEEN, rows(), from.toString(), to.toString());
    }

    /**
     * Counts the uses a member has left on all their passes.
     *
     * @param connection open transaction connection.
     * @param memberId   id of the member.
     * @return the uses left.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public int usesLeftOf(Connection connection, long memberId) {
        Number uses = runner.query(connection, SQL_USES_LEFT_OF, new ScalarHandler<Number>(), memberId);
        return uses == null ? 0 : uses.intValue();
    }

    @SneakyThrows
    public List<Pass> findWithUsesOf(Connection connection, long memberId, long facilityId) {
        return runner.query(connection, SqlQueries.get("pass.findWithUsesOfFacility"), rows(), memberId, facilityId);
    }

    @SneakyThrows
    public int usesLeftOf(Connection connection, long memberId, long facilityId) {
        Number uses = runner.query(connection, SqlQueries.get("pass.usesLeftOfFacility"),
                new ScalarHandler<Number>(), memberId, facilityId);
        return uses == null ? 0 : uses.intValue();
    }

    /**
     * Updates the uses left of a pass; fails if it changed since it was read.
     *
     * @param connection open transaction connection.
     * @param pass       pass to update; its new version is assigned to it.
     * @throws PersistenceException if the pass changed since it was read.
     */
    @SneakyThrows
    public void update(Connection connection, Pass pass) {
        assert pass != null : "the pass cannot be null";
        if (runner.update(connection, SQL_UPDATE, pass.getUsesLeft(), pass.getId(), pass.getVersion()) == 0)
            throw new PersistenceException(
                    "Pass " + pass.getId() + " changed since it was read; update cancelled");
        pass.setVersion(pass.getVersion() + 1);
    }

    /** Includes exhausted and unpriced legacy passes, newest first. */
    @SneakyThrows
    public List<Pass> findAllOf(Connection connection, long memberId) {
        return runner.query(connection, SqlQueries.get("pass.findAllOf"), rows(), memberId);
    }

    private static ResultSetHandler<List<Pass>> rows() {
        return result -> {
            List<Pass> passes = new ArrayList<>();
            while (result.next())
                passes.add(map(result));
            return passes;
        };
    }

    private static Pass map(ResultSet row) throws SQLException {
        return new Pass(row.getLong("id"), row.getInt("version"), row.getLong("memberId"),
                row.getInt("usesBought"), row.getInt("usesLeft"), LocalDate.parse(row.getString("purchasedOn")),
                row.getObject("purchaseId") == null ? null : row.getLong("purchaseId"),
                row.getObject("paidCents") == null ? null : row.getInt("paidCents"), row.getLong("facilityId"));
    }
}
