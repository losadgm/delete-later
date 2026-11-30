package ips103.app.persistence.sql.impl;

import java.sql.Connection;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Ticket;
import ips103.app.domain.entity.TicketComment;
import ips103.app.domain.entity.TicketHistoryEntry;
import ips103.app.domain.value.TicketType;
import ips103.app.persistence.Tickets;
import ips103.app.persistence.sql.impl.gateway.TicketCommentGateway;
import ips103.app.persistence.sql.impl.gateway.TicketGateway;
import ips103.app.persistence.sql.impl.gateway.TicketHistoryGateway;

/**
 * Implementation of the {@link Tickets} contract over the database.
 */
public final class SqlTickets implements Tickets {
    private final Connection connection;
    private final TicketGateway tickets = new TicketGateway();
    private final TicketCommentGateway comments = new TicketCommentGateway();
    private final TicketHistoryGateway history = new TicketHistoryGateway();

    /**
     * Creates the repository bound to an open connection.
     *
     * @param connection open connection of the transaction in progress.
     */
    public SqlTickets(Connection connection) {
        assert connection != null : "connection cannot be null";
        this.connection = connection;
    }

    /** {@inheritDoc} */
    @Override
    public Ticket save(Ticket ticket) {
        tickets.insert(connection, ticket);
        return ticket;
    }

    /** {@inheritDoc} */
    @Override
    public Ticket update(Ticket ticket) {
        tickets.update(connection, ticket);
        return ticket;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Ticket> findById(long id) {
        return tickets.findById(connection, id);
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Ticket> findOpenDuplicate(long facilityId, TicketType type, LocalDate openedOn) {
        return tickets.findOpenDuplicate(connection, facilityId, type, openedOn);
    }

    /** {@inheritDoc} */
    @Override
    public void addReporter(long ticketId, long employeeId) {
        tickets.insertReporter(connection, ticketId, employeeId);
    }

    /** {@inheritDoc} */
    @Override
    public boolean isReporter(long ticketId, long employeeId) {
        return tickets.isReporter(connection, ticketId, employeeId);
    }

    /** {@inheritDoc} */
    @Override
    public TicketComment addComment(TicketComment comment) {
        comments.insert(connection, comment);
        return comment;
    }

    /** {@inheritDoc} */
    @Override
    public TicketHistoryEntry addHistoryEntry(TicketHistoryEntry entry) {
        history.insert(connection, entry);
        return entry;
    }

    /** {@inheritDoc} */
    @Override
    public int countUnclosedAssignedTo(long employeeId) {
        return tickets.countUnclosedAssignedTo(connection, employeeId);
    }

    /** {@inheritDoc} */
    @Override
    public List<Ticket> findUnclosed() {
        return tickets.findUnclosed(connection);
    }

    /** {@inheritDoc} */
    @Override
    public List<Ticket> findLatestUnclosed(int limit) {
        return tickets.findLatestUnclosed(connection, limit);
    }

    /** {@inheritDoc} */
    @Override
    public List<Ticket> findOpenedBetween(LocalDate from, LocalDate to) {
        return tickets.findOpenedBetween(connection, from, to);
    }

    /** {@inheritDoc} */
    @Override
    public int countClosedBetween(LocalDate from, LocalDate to) {
        return history.countClosedBetween(connection, from, to);
    }

    /** {@inheritDoc} */
    @Override
    public int countUnresolvedAt(LocalDateTime at) {
        return tickets.countUnresolvedAt(connection, at);
    }

    /** {@inheritDoc} */
    @Override
    public List<Ticket> findByAssignee(long employeeId) {
        return tickets.findByAssignee(connection, employeeId);
    }

    /** {@inheritDoc} */
    @Override
    public List<Ticket> findByAuthorOrReporter(long employeeId) {
        return tickets.findByAuthorOrReporter(connection, employeeId);
    }

    /** {@inheritDoc} */
    @Override
    public List<TicketComment> findComments(long ticketId) {
        return comments.findByTicket(connection, ticketId);
    }

    /** {@inheritDoc} */
    @Override
    public List<TicketHistoryEntry> findHistory(long ticketId) {
        return history.findByTicket(connection, ticketId);
    }

    /** {@inheritDoc} */
    @Override
    public List<TicketComment> findCommentsBy(long employeeId) {
        return comments.findByAuthor(connection, employeeId);
    }

    /** {@inheritDoc} */
    @Override
    public List<TicketHistoryEntry> findHistoryBy(long employeeId) {
        return history.findByChanger(connection, employeeId);
    }
}