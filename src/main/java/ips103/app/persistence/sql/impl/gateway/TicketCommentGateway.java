package ips103.app.persistence.sql.impl.gateway;

import java.sql.Connection;

import lombok.SneakyThrows;
import org.apache.commons.dbutils.QueryRunner;
import org.apache.commons.dbutils.handlers.ScalarHandler;

import ips103.app.domain.entity.TicketComment;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.utils.SqlQueries;

import java.util.List;

import org.apache.commons.dbutils.BasicRowProcessor;
import org.apache.commons.dbutils.RowProcessor;
import org.apache.commons.dbutils.handlers.BeanListHandler;

import ips103.app.persistence.sql.impl.utils.IsoDateTimeProcessor;

/**
 * Table Data Gateway of the {@code TicketComments} table.
 */
public class TicketCommentGateway {
    private static final String SQL_INSERT = SqlQueries.get("ticketComment.insert");
    /** Maps rows with the date/time columns parsed, which the default processor cannot. */
    private static final RowProcessor ROW_PROCESSOR = new BasicRowProcessor(new IsoDateTimeProcessor());

    private static final String SQL_FIND_BY_TICKET = SqlQueries.get("ticketComment.findByTicket");
    private static final String SQL_FIND_BY_AUTHOR = SqlQueries.get("ticketComment.findByAuthor");
    private final QueryRunner runner = new QueryRunner();

    /**
     * Inserts a comment on a ticket and assigns it the generated id.
     *
     * @param connection open transaction connection.
     * @param comment    comment to insert; the generated id is assigned to it.
     * @return the generated id.
     * @throws PersistenceException if the insert fails or the database does not
     *                              generate an id.
     */
    @SneakyThrows
    public long insert(Connection connection, TicketComment comment) {
        check(comment);

        Number id = runner.insert(connection, SQL_INSERT, new ScalarHandler<Number>(),
                comment.getTicketId(), comment.getAuthorId(), comment.getKind().name(),
                comment.getText(), comment.getCreatedAt().toString());
        if (id == null)
            throw new PersistenceException("The database did not generate an id for the ticket comment");
        comment.setId(id.longValue());
        return id.longValue();
    }

    /**
     * Finds the comments of a ticket.
     *
     * @param connection open transaction connection.
     * @param ticketId   ticket to check.
     * @return the comments, oldest first, empty if there are none.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<TicketComment> findByTicket(Connection connection, long ticketId) {
        assert ticketId > 0 : "ticket id must be positive: " + ticketId;

        return runner.query(connection, SQL_FIND_BY_TICKET,
                new BeanListHandler<>(TicketComment.class, ROW_PROCESSOR), ticketId);
    }

    /**
     * Finds the comments an employee wrote, the latest first.
     *
     * @param connection open transaction connection.
     * @param employeeId id of the employee.
     * @return the comments, empty if there are none.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<TicketComment> findByAuthor(Connection connection, long employeeId) {
        return runner.query(connection, SQL_FIND_BY_AUTHOR,
                new BeanListHandler<>(TicketComment.class, ROW_PROCESSOR), employeeId);
    }

    /** Checks the preconditions of the comment to insert. */
    private static void check(TicketComment comment) {
        assert comment != null : "comment cannot be null";
        assert comment.getTicketId() > 0 : "ticketId must be positive: " + comment.getTicketId();
        assert comment.getAuthorId() > 0 : "authorId must be positive: " + comment.getAuthorId();
        assert comment.getKind() != null : "kind cannot be null";
        assert comment.getText() != null && comment.getText().isBlank() == false : "text cannot be blank";
        assert comment.getCreatedAt() != null : "createdAt cannot be null";
    }
}