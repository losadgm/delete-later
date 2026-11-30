package ips103.app.persistence.sql.impl.gateway;

import java.sql.Connection;
import java.util.List;

import org.apache.commons.dbutils.QueryRunner;
import org.apache.commons.dbutils.handlers.BeanListHandler;
import org.apache.commons.dbutils.handlers.ScalarHandler;

import ips103.app.domain.entity.BookingAttendee;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.utils.SqlQueries;
import lombok.SneakyThrows;

/**
 * Table Data Gateway of the {@code BookingAttendees} table.
 */
public class BookingAttendeeGateway {
    private static final int INITIAL_VERSION = 1;

    private static final String SQL_INSERT = SqlQueries.get("bookingAttendee.insert");
    private static final String SQL_FIND_BY_BOOKING = SqlQueries.get("bookingAttendee.findByBooking");
    private static final String SQL_DELETE_BY_BOOKING = SqlQueries.get("bookingAttendee.deleteByBooking");

    private final QueryRunner runner = new QueryRunner();

    /**
     * Inserts an attendee of a booking.
     *
     * @param connection open transaction connection.
     * @param attendee   attendee to insert; its id and version are assigned to it.
     * @throws PersistenceException if the insert fails.
     */
    @SneakyThrows
    public void insert(Connection connection, BookingAttendee attendee) {
        assert attendee != null : "the attendee cannot be null";
        Number id = runner.insert(connection, SQL_INSERT, new ScalarHandler<Number>(), attendee.getBookingId(),
                attendee.getMemberId(), attendee.getPassId());
        if (id == null)
            throw new PersistenceException("The database did not generate an id for the attendee");
        attendee.setId(id.longValue());
        attendee.setVersion(INITIAL_VERSION);
    }

    /**
     * Finds the attendees of a booking.
     *
     * @param connection open transaction connection.
     * @param bookingId  id of the booking.
     * @return its attendees, in the order they were added.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<BookingAttendee> findByBooking(Connection connection, long bookingId) {
        return runner.query(connection, SQL_FIND_BY_BOOKING, new BeanListHandler<>(BookingAttendee.class),
                bookingId);
    }

    /**
     * Deletes the attendees of a booking, before writing the new ones.
     *
     * @param connection open transaction connection.
     * @param bookingId  id of the booking.
     * @throws PersistenceException if the delete fails.
     */
    @SneakyThrows
    public void deleteByBooking(Connection connection, long bookingId) {
        runner.update(connection, SQL_DELETE_BY_BOOKING, bookingId);
    }
}
