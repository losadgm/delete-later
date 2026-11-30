package ips103.app.persistence.sql.impl.gateway;

import java.sql.Connection;
import java.util.List;
import java.util.Optional;

import lombok.SneakyThrows;
import org.apache.commons.dbutils.QueryRunner;
import org.apache.commons.dbutils.handlers.BeanListHandler;

import ips103.app.domain.entity.Facility;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.utils.SqlQueries;

/**
 * Table Data Gateway of the {@code Facilities} table.
 */
public class FacilityGateway {
    private static final String SQL_UPDATE_TEAM = SqlQueries.get("facility.updateTeam");
    private static final String SQL_FIND_ALL = SqlQueries.get("facility.findAll");
    private static final String SQL_FIND_BY_ID = SqlQueries.get("facility.findById");

    private final QueryRunner runner = new QueryRunner();

    /**
     * Finds all the facilities.
     *
     * @param connection open transaction connection.
     * @return the facilities, empty if there are none.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<Facility> findAll(Connection connection) {
        return runner.query(connection, SQL_FIND_ALL, new BeanListHandler<>(Facility.class));
    }

    /**
     * Finds a facility by id.
     *
     * @param connection open transaction connection.
     * @param id         facility id.
     * @return the facility found, or {@code Optional.empty()} if it does not
     *         exist.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public Optional<Facility> findById(Connection connection, long id) {
        assert id > 0 : "facility id must be positive: " + id;

        return runner.query(connection, SQL_FIND_BY_ID, new BeanListHandler<>(Facility.class), id).stream()
                .findFirst();
    }

    /** Assigns a team without overwriting a concurrent update. */
    @SneakyThrows
    public void updateTeam(Connection connection, Facility facility) {
        int affected = runner.update(connection, SQL_UPDATE_TEAM, facility.getWorkTeamId(),
                facility.getId(), facility.getVersion());
        if (affected != 1)
            throw new PersistenceException("Facility " + facility.getId() + " changed since it was read");
        facility.setVersion(facility.getVersion() + 1);
    }

}
