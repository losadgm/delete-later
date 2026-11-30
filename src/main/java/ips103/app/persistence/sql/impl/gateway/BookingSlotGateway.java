package ips103.app.persistence.sql.impl.gateway;

import java.sql.Connection;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.dbutils.QueryRunner;
import org.apache.commons.dbutils.ResultSetHandler;
import org.apache.commons.dbutils.handlers.ScalarHandler;

import ips103.app.domain.entity.BookingSlot;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.utils.SqlQueries;
import lombok.SneakyThrows;

/**
 * Table Data Gateway of the {@code BookingSlots} table.
 */
public class BookingSlotGateway {
    private static final int INITIAL_VERSION = 1;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private static final String SQL_INSERT = SqlQueries.get("bookingSlot.insert");
    private static final String SQL_FIND_BY_BOOKING = SqlQueries.get("bookingSlot.findByBooking");

    private final QueryRunner runner = new QueryRunner();

    /**
     * Inserts a slot of a booking.
     *
     * @param connection open transaction connection.
     * @param slot       slot to insert; its id and version are assigned to it.
     * @throws PersistenceException if the database generates no id.
     */
    @SneakyThrows
    public void insert(Connection connection, BookingSlot slot) {
        assert slot != null : "the slot cannot be null";
        Number id = runner.insert(connection, SQL_INSERT, new ScalarHandler<Number>(), slot.getBookingId(),
                TIME.format(slot.getStart()), TIME.format(slot.getEnd()));
        if (id == null)
            throw new PersistenceException("The database did not generate an id for the slot");
        slot.setId(id.longValue());
        slot.setVersion(INITIAL_VERSION);
    }

    /**
     * Finds the slots of a booking.
     *
     * @param connection open transaction connection.
     * @param bookingId  id of the booking.
     * @return its slots, the first one first.
     */
    @SneakyThrows
    public List<BookingSlot> findByBooking(Connection connection, long bookingId) {
        ResultSetHandler<List<BookingSlot>> rows = result -> {
            List<BookingSlot> slots = new ArrayList<>();
            while (result.next())
                slots.add(new BookingSlot(result.getLong("id"), result.getInt("version"), result.getLong("bookingId"),
                        LocalDateTime.parse(result.getString("startsAt")),
                        LocalDateTime.parse(result.getString("endsAt"))));
            return slots;
        };
        return runner.query(connection, SQL_FIND_BY_BOOKING, rows, bookingId);
    }
}
