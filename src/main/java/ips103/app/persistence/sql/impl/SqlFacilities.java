package ips103.app.persistence.sql.impl;

import java.sql.Connection;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Facility;
import ips103.app.persistence.Facilities;
import ips103.app.persistence.sql.impl.gateway.FacilityGateway;

/**
 * Implementation of the {@link Facilities} contract over the database.
 */
public final class SqlFacilities implements Facilities {
    private final Connection connection;
    private final FacilityGateway facilities = new FacilityGateway();

    /**
     * Creates the repository bound to an open connection.
     *
     * @param connection open connection of the transaction in progress.
     */
    public SqlFacilities(Connection connection) {
        assert connection != null : "connection cannot be null";
        this.connection = connection;
    }

    /** {@inheritDoc} */
    @Override
    public List<Facility> findAll() {
        return facilities.findAll(connection);
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Facility> findById(long id) {
        return facilities.findById(connection, id);
    }

    @Override
    public void updateTeam(Facility facility) {
        facilities.updateTeam(connection, facility);
    }

}
