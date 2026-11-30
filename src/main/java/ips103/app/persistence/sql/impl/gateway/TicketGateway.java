package ips103.app.persistence.sql.impl.gateway;

import java.sql.Connection;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import lombok.SneakyThrows;
import org.apache.commons.dbutils.BasicRowProcessor;
import org.apache.commons.dbutils.QueryRunner;
import org.apache.commons.dbutils.RowProcessor;
import org.apache.commons.dbutils.handlers.BeanListHandler;
import org.apache.commons.dbutils.handlers.ScalarHandler;

import ips103.app.domain.entity.Ticket;
import ips103.app.domain.value.TicketType;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.utils.IsoDateTimeProcessor;
import ips103.app.persistence.sql.impl.utils.SqlQueries;

/**
 * Table Data Gateway of the {@code Tickets} and {@code TicketReporters} tables.
 */
public class TicketGateway {
    /** Initial version assigned by the database on insert. */
    private static final int INITIAL_VERSION = 1;

    /** Maps rows with the date/time columns parsed, which the default processor cannot. */
    private static final RowProcessor ROW_PROCESSOR = new BasicRowProcessor(new IsoDateTimeProcessor());
    
    private static final String SQL_FIND_BY_AUTHOR_OR_REPORTER = SqlQueries.get("ticket.findByAuthorOrReporter");
    private static final String SQL_UPDATE = SqlQueries.get("ticket.update");
    private static final String SQL_FIND_BY_ASSIGNEE = SqlQueries.get("ticket.findByAssignee");
    private static final String SQL_FIND_UNCLOSED = SqlQueries.get("ticket.findUnclosed");
    private static final String SQL_FIND_LATEST_UNCLOSED = SqlQueries.get("ticket.findLatestUnclosed");
    private static final String SQL_FIND_OPENED_BETWEEN = SqlQueries.get("ticket.findOpenedBetween");
    private static final String SQL_COUNT_UNRESOLVED_AT = SqlQueries.get("ticket.countUnresolvedAt");
    private static final String SQL_INSERT = SqlQueries.get("ticket.insert");
    private static final String SQL_FIND_BY_ID = SqlQueries.get("ticket.findById");
    private static final String SQL_FIND_OPEN_DUPLICATE = SqlQueries.get("ticket.findOpenDuplicate");
    private static final String SQL_INSERT_REPORTER = SqlQueries.get("ticket.insertReporter");
    private static final String SQL_IS_REPORTER = SqlQueries.get("ticket.isReporter");
    private static final String SQL_COUNT_UNCLOSED_ASSIGNED_TO = SqlQueries.get("ticket.countUnclosedAssignedTo");

    private final QueryRunner runner = new QueryRunner();

    /**
     * Inserts a ticket and assigns it the generated id and version.
     *
     * @param connection open transaction connection.
     * @param ticket     ticket to insert; the generated id and version are
     *                   assigned to it.
     * @return the generated id.
     * @throws PersistenceException if the insert fails or the database does not
     *                              generate an id.
     */
    @SneakyThrows
    public long insert(Connection connection, Ticket ticket) {
        check(ticket);

        Number id = runner.insert(connection, SQL_INSERT, new ScalarHandler<Number>(),
                ticket.getFacilityId(), ticket.getType().name(), ticket.getDescription(),
                ticket.getStatus().name(), ticket.getAuthorId(), ticket.getAssigneeId(),
                ticket.getOpenedOn().toString(), ticket.getCreatedAt().toString(),
                ticket.getUpdatedAt().toString());
        if (id == null)
            throw new PersistenceException("The database did not generate an id for the ticket");
        ticket.setId(id.longValue());
        ticket.setVersion(INITIAL_VERSION);
        return id.longValue();
    }

    /**
     * Finds a ticket by id.
     *
     * @param connection open transaction connection.
     * @param id         ticket id.
     * @return the ticket found, or {@code Optional.empty()} if it does not exist.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public Optional<Ticket> findById(Connection connection, long id) {
        assert id > 0 : "ticket id must be positive: " + id;

        return runner.query(connection, SQL_FIND_BY_ID,
                new BeanListHandler<>(Ticket.class, ROW_PROCESSOR), id).stream().findFirst();
    }

    /**
     * Finds the open ticket (not closed) of the same facility, type and day, if
     * there is one.
     *
     * @param connection open transaction connection.
     * @param facilityId facility of the ticket.
     * @param type       type of the ticket.
     * @param openedOn   day the ticket was opened.
     * @return the duplicate found, or {@code Optional.empty()} if there is none.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public Optional<Ticket> findOpenDuplicate(Connection connection, long facilityId, TicketType type,
            LocalDate openedOn) {
        assert facilityId > 0 : "facility id must be positive: " + facilityId;
        assert type != null : "type cannot be null";
        assert openedOn != null : "openedOn cannot be null";

        return runner.query(connection, SQL_FIND_OPEN_DUPLICATE, new BeanListHandler<>(Ticket.class, ROW_PROCESSOR),
                facilityId, type.name(), openedOn.toString()).stream().findFirst();
    }

    /**
     * Adds an employee as reporter of a ticket (for whoever reported a merged
     * duplicate; the author counts implicitly).
     *
     * @param connection open transaction connection.
     * @param ticketId   ticket to report.
     * @param employeeId employee that reports it.
     * @throws PersistenceException if the insert fails.
     */
    @SneakyThrows
    public void insertReporter(Connection connection, long ticketId, long employeeId) {
        assert ticketId > 0 : "ticket id must be positive: " + ticketId;
        assert employeeId > 0 : "employee id must be positive: " + employeeId;

        runner.update(connection, SQL_INSERT_REPORTER, ticketId, employeeId);
    }

    /**
     * Checks whether an employee is already a reporter of a ticket.
     *
     * @param connection open transaction connection.
     * @param ticketId   ticket to check.
     * @param employeeId employee to check.
     * @return {@code true} if the employee already reported the ticket.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public boolean isReporter(Connection connection, long ticketId, long employeeId) {
        assert ticketId > 0 : "ticket id must be positive: " + ticketId;
        assert employeeId > 0 : "employee id must be positive: " + employeeId;

        long count = runner.query(connection, SQL_IS_REPORTER, new ScalarHandler<Number>(),
                ticketId, employeeId).longValue();
        return count > 0;
    }

    /** Checks the preconditions of the ticket to insert. */
    private static void check(Ticket ticket) {
        assert ticket != null : "ticket cannot be null";
        assert ticket.getFacilityId() > 0 : "facilityId must be positive: " + ticket.getFacilityId();
        assert ticket.getType() != null : "type cannot be null";
        assert ticket.getDescription() != null && ticket.getDescription().isBlank() == false
                : "description cannot be blank";
        assert ticket.getStatus() != null : "status cannot be null";
        assert ticket.getAuthorId() > 0 : "authorId must be positive: " + ticket.getAuthorId();
        assert ticket.getOpenedOn() != null : "openedOn cannot be null";
        assert ticket.getCreatedAt() != null : "createdAt cannot be null";
        assert ticket.getUpdatedAt() != null : "updatedAt cannot be null";
    }

    /**
     * Counts the tickets assigned to an employee that are not closed yet.
     *
     * @param connection open transaction connection.
     * @param employeeId employee to check.
     * @return the number of unclosed tickets assigned to the employee.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public int countUnclosedAssignedTo(Connection connection, long employeeId) {
        assert employeeId > 0 : "employee id must be positive: " + employeeId;

        return runner.query(connection, SQL_COUNT_UNCLOSED_ASSIGNED_TO, new ScalarHandler<Number>(), employeeId)
                .intValue();
    }
    /**
     * Finds the tickets that are not closed yet.
     *
     * @param connection open transaction connection.
     * @return the tickets, by facility and oldest first, empty if there are none.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<Ticket> findUnclosed(Connection connection) {
        return runner.query(connection, SQL_FIND_UNCLOSED, new BeanListHandler<>(Ticket.class, ROW_PROCESSOR));
    }

    /**
     * Finds the most recently created tickets that are not closed yet.
     *
     * @param connection open transaction connection.
     * @param limit      how many tickets to return at most.
     * @return the tickets, newest first, empty if there are none.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<Ticket> findLatestUnclosed(Connection connection, int limit) {
        assert limit > 0 : "limit must be positive: " + limit;

        return runner.query(connection, SQL_FIND_LATEST_UNCLOSED,
                new BeanListHandler<>(Ticket.class, ROW_PROCESSOR), limit);
    }

    /**
     * Counts the tickets opened before a moment and not closed until it. A ticket
     * closed without a history entry is taken as closed when it was last updated.
     *
     * @param connection open transaction connection.
     * @param at         the moment.
     * @return how many tickets were unresolved then.
     */
    @SneakyThrows
    public int countUnresolvedAt(Connection connection, LocalDateTime at) {
        assert at != null : "the moment cannot be null";
        String moment = at.toString();
        return runner.query(connection, SQL_COUNT_UNRESOLVED_AT, new ScalarHandler<Number>(), moment, moment)
                .intValue();
    }

    /**
     * Finds the tickets opened within some days.
     *
     * @param connection open transaction connection.
     * @param from       first day, included.
     * @param to         last day, included.
     * @return the tickets, oldest first, empty if there are none.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<Ticket> findOpenedBetween(Connection connection, LocalDate from, LocalDate to) {
        assert from != null && to != null : "the days cannot be null";
        return runner.query(connection, SQL_FIND_OPENED_BETWEEN, new BeanListHandler<>(Ticket.class, ROW_PROCESSOR),
                from.toString(), to.toString());
    }

    /**
     * Finds the tickets assigned to an employee.
     *
     * @param connection open transaction connection.
     * @param employeeId employee to check.
     * @return the tickets, newest first, empty if there are none.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<Ticket> findByAssignee(Connection connection, long employeeId) {
        assert employeeId > 0 : "employee id must be positive: " + employeeId;

        return runner.query(connection, SQL_FIND_BY_ASSIGNEE,
                new BeanListHandler<>(Ticket.class, ROW_PROCESSOR), employeeId);
    }

        /**
     * Updates the status and assignee of a ticket; fails if it changed since it
     * was read, so that change is not lost.
     *
     * @param connection open transaction connection.
     * @param ticket     ticket with the data to save (identified by id and
     *                   version); its version is increased.
     * @return the number of affected rows (1 if it was updated).
     * @throws PersistenceException if the row changed since it was read, or the
     *                              update fails.
     */
    @SneakyThrows
    public int update(Connection connection, Ticket ticket) {
        check(ticket);
        assert ticket.getId() > 0 : "ticket id must be positive: " + ticket.getId();

        int rows = runner.update(connection, SQL_UPDATE, ticket.getStatus().name(), ticket.getAssigneeId(),
                ticket.getUpdatedAt().toString(), ticket.getId(), ticket.getVersion());
        if (rows == 0)
            throw new PersistenceException("Ticket " + ticket.getId()
                    + " changed since it was read; update cancelled");
        ticket.setVersion(ticket.getVersion() + 1);
        return rows;
    }

    
    /**
     * Finds the tickets an employee created or reported as a duplicate.
     *
     * @param connection open transaction connection.
     * @param employeeId employee to check.
     * @return the tickets, newest first, empty if there are none.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<Ticket> findByAuthorOrReporter(Connection connection, long employeeId) {
        assert employeeId > 0 : "employee id must be positive: " + employeeId;

        return runner.query(connection, SQL_FIND_BY_AUTHOR_OR_REPORTER,
                new BeanListHandler<>(Ticket.class, ROW_PROCESSOR), employeeId, employeeId);
    }
}