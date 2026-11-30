package ips103.app.persistence.sql.impl;

import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Pass;
import ips103.app.persistence.Passes;
import ips103.app.persistence.sql.impl.gateway.PassGateway;

/**
 * SQL repository of the passes, within the transaction of its connection.
 */
public final class SqlPasses implements Passes {
    private final Connection connection;
    private final PassGateway passes = new PassGateway();

    /**
     * Creates the repository.
     *
     * @param connection open transaction connection.
     */
    public SqlPasses(Connection connection) {
        assert connection != null : "connection cannot be null";
        this.connection = connection;
    }

    /** {@inheritDoc} */
    @Override
    public Pass save(Pass pass) {
        passes.insert(connection, pass);
        return pass;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Pass> findById(long id) {
        return passes.findById(connection, id);
    }

    /** {@inheritDoc} */
    @Override
    public List<Pass> findAllOf(long memberId) {
        return passes.findAllOf(connection, memberId);
    }

    @Override
    public List<Pass> findWithUsesOf(long memberId) {
        return passes.findWithUsesOf(connection, memberId);
    }

    /** {@inheritDoc} */
    @Override
    public List<Pass> findPurchasedBetween(LocalDate from, LocalDate to) {
        return passes.findPurchasedBetween(connection, from, to);
    }

    /** {@inheritDoc} */
    @Override
    public int usesLeftOf(long memberId) {
        return passes.usesLeftOf(connection, memberId);
    }

    @Override
    public List<Pass> findWithUsesOf(long memberId, long facilityId) {
        return passes.findWithUsesOf(connection, memberId, facilityId);
    }

    @Override
    public int usesLeftOf(long memberId, long facilityId) {
        return passes.usesLeftOf(connection, memberId, facilityId);
    }

    /** {@inheritDoc} */
    @Override
    public void update(Pass pass) {
        passes.update(connection, pass);
    }
}
