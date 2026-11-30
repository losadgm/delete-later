package ips103.app.persistence.sql.impl.gateway;

import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;

import lombok.SneakyThrows;

import org.apache.commons.dbutils.BasicRowProcessor;
import org.apache.commons.dbutils.QueryRunner;
import org.apache.commons.dbutils.RowProcessor;
import org.apache.commons.dbutils.handlers.BeanListHandler;
import org.apache.commons.dbutils.handlers.ScalarHandler;

import ips103.app.domain.entity.TicketHistoryEntry;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.utils.IsoDateTimeProcessor;
import ips103.app.persistence.sql.impl.utils.SqlQueries;

/**
 * Table Data Gateway of the {@code TicketHistory} table.
 */
public class TicketHistoryGateway {
    private static final String SQL_INSERT = SqlQueries.get("ticketHistory.insert");
    private static final String SQL_FIND_BY_TICKET = SqlQueries.get("ticketHistory.findByTicket");
    private static final String SQL_FIND_BY_CHANGER = SqlQueries.get("ticketHistory.findByChanger");
    private static final String SQL_COUNT_CLOSED_BETWEEN = SqlQueries.get("ticketHistory.countClosedBetween");
    /** Maps rows with the date/time columns parsed, which the default processor cannot. */
    private static final RowProcessor ROW_PROCESSOR = new BasicRowProcessor(new IsoDateTimeProcessor());
    private final QueryRunner runner = new QueryRunner();

    /**
     * Inserts an entry in the audit trail of a ticket and assigns it the
     * generated id.
     *
     * @param connection open transaction connection.
     * @param entry      entry to insert; the generated id is assigned to it.
     * @return the generated id.
     * @throws PersistenceException if the insert fails or the database does not
     *                              generate an id.
     */
    @SneakyThrows
    public long insert(Connection connection, TicketHistoryEntry entry) {
        check(entry);

        Number id = runner.insert(connection, SQL_INSERT, new ScalarHandler<Number>(),
                entry.getTicketId(), entry.getChangedById(), entry.getField(),
                entry.getOldValue(), entry.getNewValue(), entry.getChangedAt().toString());
        if (id == null)
            throw new PersistenceException("The database did not generate an id for the history entry");
        entry.setId(id.longValue());
        return id.longValue();
    }
    /**
     * Finds the audit trail of a ticket.
     *
     * @param connection open transaction connection.
     * @param ticketId   ticket to check.
     * @return the entries, oldest first, empty if there are none.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<TicketHistoryEntry> findByTicket(Connection connection, long ticketId) {
        assert ticketId > 0 : "ticket id must be positive: " + ticketId;

        return runner.query(connection, SQL_FIND_BY_TICKET,
                new BeanListHandler<>(TicketHistoryEntry.class, ROW_PROCESSOR), ticketId);
    }

    /**
     * Finds the changes an employee made, the latest first.
     *
     * @param connection open transaction connection.
     * @param employeeId id of the employee.
     * @return the entries, empty if there are none.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<TicketHistoryEntry> findByChanger(Connection connection, long employeeId) {
        return runner.query(connection, SQL_FIND_BY_CHANGER,
                new BeanListHandler<>(TicketHistoryEntry.class, ROW_PROCESSOR), employeeId);
    }

    /** Checks the preconditions of the entry to insert. */
    private static void check(TicketHistoryEntry entry) {
        assert entry != null : "entry cannot be null";
        assert entry.getTicketId() > 0 : "ticketId must be positive: " + entry.getTicketId();
        assert entry.getField() != null && entry.getField().isBlank() == false : "field cannot be blank";
        assert entry.getChangedAt() != null : "changedAt cannot be null";
    }

    /**
     * Counts the tickets whose state changed to closed within some days.
     *
     * @param connection open transaction connection.
     * @param from       first day, included.
     * @param to         last day, included.
     * @return how many tickets were closed.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public int countClosedBetween(Connection connection, LocalDate from, LocalDate to) {
        assert from != null && to != null : "the days cannot be null";
        return runner.query(connection, SQL_COUNT_CLOSED_BETWEEN, new ScalarHandler<Number>(),
                from.atStartOfDay().toString(), to.plusDays(1).atStartOfDay().toString()).intValue();
    }
}
