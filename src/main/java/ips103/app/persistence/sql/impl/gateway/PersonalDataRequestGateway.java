package ips103.app.persistence.sql.impl.gateway;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import lombok.SneakyThrows;
import org.apache.commons.dbutils.QueryRunner;
import org.apache.commons.dbutils.handlers.ScalarHandler;

import ips103.app.domain.entity.PersonalDataRequest;
import ips103.app.domain.value.PersonalDataRequestStatus;
import ips103.app.domain.value.PersonalDataRight;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.utils.SqlQueries;

/**
 * Table Data Gateway of the {@code PersonalDataRequests} table.
 */
public class PersonalDataRequestGateway {
    /** Initial version assigned by the database on insert. */
    private static final int INITIAL_VERSION = 1;

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private static final String SQL_INSERT = SqlQueries.get("personalDataRequest.insert");
    private static final String SQL_UPDATE = SqlQueries.get("personalDataRequest.update");
    private static final String SQL_FIND_BY_ID = SqlQueries.get("personalDataRequest.findById");
    private static final String SQL_FIND_OF_PERSON = SqlQueries.get("personalDataRequest.findOfPerson");
    private static final String SQL_FIND_PENDING = SqlQueries.get("personalDataRequest.findPending");
    private static final String SQL_FIND_ALL = SqlQueries.get("personalDataRequest.findAll");

    private final QueryRunner runner = new QueryRunner();

    /**
     * Inserts a request and assigns it the generated id and version.
     *
     * @param connection open transaction connection.
     * @param request    request to insert; the generated id and version are
     *                   assigned to it.
     * @return the generated id.
     * @throws PersistenceException if the insert fails or the database does not
     *                              generate an id.
     */
    @SneakyThrows
    public long insert(Connection connection, PersonalDataRequest request) {
        assert request != null : "the request cannot be null";
        assert request.getPersonId() > 0 && request.getActedBy() > 0 : "the people must be saved first";
        assert request.getKind() != null && request.getRequestedAt() != null : "kind and time are needed";
        assert request.getStatus() != null && request.getDetail() != null : "status and detail are needed";

        Number id = runner.insert(connection, SQL_INSERT, new ScalarHandler<Number>(), request.getPersonId(),
                request.getKind().name(), request.getActedBy(), TIME.format(request.getRequestedAt()),
                request.getStatus().name(), request.getDetail(), request.getResolvedBy(),
                resolvedAt(request));
        if (id == null)
            throw new PersistenceException("The database did not generate an id for the request");
        request.setId(id.longValue());
        request.setVersion(INITIAL_VERSION);
        return id.longValue();
    }

    /**
     * Saves how a request was resolved; fails if it changed since it was read.
     *
     * @param connection open transaction connection.
     * @param request    request identified by id and version; its version is
     *                   increased.
     * @throws PersistenceException if the row changed since it was read, or the
     *                              update fails.
     */
    @SneakyThrows
    public void update(Connection connection, PersonalDataRequest request) {
        assert request != null && request.getId() > 0 : "the request must be saved first";
        assert request.getStatus() != null && request.getDetail() != null : "status and detail are needed";

        int rows = runner.update(connection, SQL_UPDATE, request.getStatus().name(), request.getDetail(),
                request.getResolvedBy(), resolvedAt(request), request.getId(), request.getVersion());
        if (rows == 0)
            throw new PersistenceException("Request " + request.getId() + " changed since it was read");
        request.setVersion(request.getVersion() + 1);
    }

    /**
     * Finds a request by id.
     *
     * @param connection open transaction connection.
     * @param id         id of the request.
     * @return the request, or {@code Optional.empty()} if there is none.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public Optional<PersonalDataRequest> findById(Connection connection, long id) {
        assert id > 0 : "request id must be positive: " + id;
        return runner.query(connection, SQL_FIND_BY_ID, PersonalDataRequestGateway::requests, id).stream()
                .findFirst();
    }

    /**
     * Finds the requests over the data of a person.
     *
     * @param connection open transaction connection.
     * @param personId   person whose data they were exercised over.
     * @return the requests, the latest first, empty if there are none.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<PersonalDataRequest> findOfPerson(Connection connection, long personId) {
        assert personId > 0 : "person id must be positive: " + personId;
        return runner.query(connection, SQL_FIND_OF_PERSON, PersonalDataRequestGateway::requests, personId);
    }

    /**
     * Finds the requests waiting for the administrator.
     *
     * @param connection open transaction connection.
     * @return the requests, the oldest first, empty if there are none.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<PersonalDataRequest> findPending(Connection connection) {
        return runner.query(connection, SQL_FIND_PENDING, PersonalDataRequestGateway::requests);
    }

    /**
     * Finds every request.
     *
     * @param connection open transaction connection.
     * @return the requests, the latest first, empty if there are none.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<PersonalDataRequest> findAll(Connection connection) {
        return runner.query(connection, SQL_FIND_ALL, PersonalDataRequestGateway::requests);
    }

    private static String resolvedAt(PersonalDataRequest request) {
        return request.getResolvedAt() == null ? null : TIME.format(request.getResolvedAt());
    }

    private static List<PersonalDataRequest> requests(ResultSet rows) throws SQLException {
        List<PersonalDataRequest> requests = new ArrayList<>();
        while (rows.next()) {
            long resolvedBy = rows.getLong("resolvedBy");
            Long by = rows.wasNull() ? null : resolvedBy;
            String resolvedAt = rows.getString("resolvedAt");
            requests.add(new PersonalDataRequest(rows.getLong("id"), rows.getInt("version"),
                    rows.getLong("personId"), PersonalDataRight.valueOf(rows.getString("kind")),
                    rows.getLong("actedBy"), LocalDateTime.parse(rows.getString("requestedAt")),
                    PersonalDataRequestStatus.valueOf(rows.getString("status")), rows.getString("detail"), by,
                    resolvedAt == null ? null : LocalDateTime.parse(resolvedAt)));
        }
        return requests;
    }
}
