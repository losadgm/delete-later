package ips103.app.persistence.sql.impl.gateway;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.apache.commons.dbutils.QueryRunner;
import org.apache.commons.dbutils.ResultSetHandler;
import org.apache.commons.dbutils.handlers.ScalarHandler;

import ips103.app.domain.entity.Booking;
import ips103.app.domain.value.BookingCriteria;
import ips103.app.domain.value.BookingKind;
import ips103.app.domain.value.BookingStatus;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.utils.SqlQueries;
import lombok.SneakyThrows;

/**
 * Table Data Gateway of the {@code Bookings} table. It reads and writes the
 * booking alone: {@link BookingAttendeeGateway} handles its attendees.
 */
public class BookingGateway {
    private static final int INITIAL_VERSION = 1;
    /** Always with seconds, so two times compare as text in the queries. */
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private static final String SQL_INSERT = SqlQueries.get("booking.insert");
    private static final String SQL_FIND_BY_ID = SqlQueries.get("booking.findById");
    private static final String SQL_FIND_ACTIVE_OVERLAPPING = SqlQueries.get("booking.findActiveOverlapping");
    private static final String SQL_FIND_ACTIVE_OF_FACILITY_BETWEEN = SqlQueries
            .get("booking.findActiveOfFacilityBetween");
    private static final String SQL_FIND_OF_MEMBER = SqlQueries.get("booking.findOfMember");
    private static final String SQL_FIND_ACTIVE_OF_MEMBER_BETWEEN = SqlQueries
            .get("booking.findActiveOfMemberBetween");
    private static final String SQL_UPDATE = SqlQueries.get("booking.update");
    private static final String SQL_COUNT_OF_MEMBER = SqlQueries.get("booking.countOfMember");
    private static final String SQL_FIND_PAGE_OF_MEMBER = SqlQueries.get("booking.findPageOfMember");
    private static final String SQL_COUNT_OF_MEMBER_BEFORE = SqlQueries.get("booking.countOfMemberBefore");

    private final QueryRunner runner = new QueryRunner();

    /**
     * Inserts a booking.
     *
     * @param connection open transaction connection.
     * @param booking    booking to insert; its id and version are assigned to it.
     * @return the generated id.
     * @throws PersistenceException if the insert fails.
     */
    @SneakyThrows
    public long insert(Connection connection, Booking booking) {
        assert booking != null : "the booking cannot be null";
        Number id = runner.insert(connection, SQL_INSERT, new ScalarHandler<Number>(), booking.getFacilityId(),
                booking.getBookerId(), booking.getKind().name(), TIME.format(booking.getStart()),
                booking.getStatus().name(), TIME.format(booking.getCreatedAt()),
                TIME.format(booking.getUpdatedAt()));
        if (id == null)
            throw new PersistenceException("The database did not generate an id for the booking");
        booking.setId(id.longValue());
        booking.setVersion(INITIAL_VERSION);
        return id.longValue();
    }

    /**
     * Finds a booking by id, without its attendees.
     *
     * @param connection open transaction connection.
     * @param id         id of the booking.
     * @return the booking, or {@code Optional.empty()} if there is none.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public Optional<Booking> findById(Connection connection, long id) {
        return runner.query(connection, SQL_FIND_BY_ID, rows(), id).stream().findFirst();
    }

    /**
     * Finds the active bookings of a facility that share time with a range.
     *
     * @param connection open transaction connection.
     * @param facilityId id of the facility.
     * @param from       start of the range.
     * @param to         end of the range.
     * @return the overlapping bookings, by start.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<Booking> findActiveOverlapping(Connection connection, long facilityId, LocalDateTime from,
            LocalDateTime to) {
        return runner.query(connection, SQL_FIND_ACTIVE_OVERLAPPING, rows(), facilityId, TIME.format(to),
                TIME.format(from));
    }

    /**
     * Finds the active bookings of a facility that start in a range.
     *
     * @param connection open transaction connection.
     * @param facilityId id of the facility.
     * @param from       first start included.
     * @param to         first start no longer included.
     * @return the bookings, by start.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<Booking> findActiveOfFacilityBetween(Connection connection, long facilityId, LocalDateTime from,
            LocalDateTime to) {
        return runner.query(connection, SQL_FIND_ACTIVE_OF_FACILITY_BETWEEN, rows(), facilityId,
                TIME.format(from), TIME.format(to));
    }

    /**
     * Finds the bookings a member attends, latest first.
     *
     * @param connection open transaction connection.
     * @param memberId   id of the member.
     * @return the bookings.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<Booking> findOfMember(Connection connection, long memberId) {
        return runner.query(connection, SQL_FIND_OF_MEMBER, rows(), memberId);
    }

    /**
     * Finds the active bookings a member attends that start strictly inside a range.
     *
     * @param connection open transaction connection.
     * @param memberId   id of the member.
     * @param from       start of the range, excluded.
     * @param to         end of the range, excluded.
     * @return the bookings, by start.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<Booking> findActiveOfMemberBetween(Connection connection, long memberId, LocalDateTime from,
            LocalDateTime to) {
        return runner.query(connection, SQL_FIND_ACTIVE_OF_MEMBER_BETWEEN, rows(), memberId, TIME.format(from),
                TIME.format(to));
    }

    /**
     * Updates the status and the time of the last change of a booking and raises its
     * version; fails if it changed since it was read.
     *
     * @param connection open transaction connection.
     * @param booking    booking to update; its new version is assigned to it.
     * @throws PersistenceException if the booking changed since it was read.
     */
    @SneakyThrows
    public void update(Connection connection, Booking booking) {
        assert booking != null : "the booking cannot be null";
        if (runner.update(connection, SQL_UPDATE, booking.getStatus().name(), TIME.format(booking.getUpdatedAt()),
                booking.getId(), booking.getVersion()) == 0)
            throw new PersistenceException(
                    "Booking " + booking.getId() + " changed since it was read; update cancelled");
        booking.setVersion(booking.getVersion() + 1);
    }

    /**
     * Finds a page of the bookings a member attends that match a criteria, in its
     * order.
     *
     * @param connection open transaction connection.
     * @param memberId   id of the member.
     * @param criteria   filter and sort of the bookings.
     * @param now        current date and time, which tells the bookings that are done.
     * @param offset     bookings to skip.
     * @param limit      most bookings to return.
     * @return the bookings of the page.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public List<Booking> findPageOfMember(Connection connection, long memberId, BookingCriteria criteria,
            LocalDateTime now, int offset, int limit) {
        assert criteria != null && now != null : "the criteria and the time cannot be null";
        Object[] filter = filter(memberId, criteria, now);
        Object[] parameters = java.util.Arrays.copyOf(filter, filter.length + 2);
        parameters[filter.length] = limit;
        parameters[filter.length + 1] = offset;
        return runner.query(connection, SQL_FIND_PAGE_OF_MEMBER.replace("{orderBy}", orderBy(criteria)), rows(),
                parameters);
    }

    /**
     * Counts the bookings a member attends that match a criteria.
     *
     * @param connection open transaction connection.
     * @param memberId   id of the member.
     * @param criteria   filter of the bookings.
     * @param now        current date and time, which tells the bookings that are done.
     * @return the number of bookings.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public long countOfMember(Connection connection, long memberId, BookingCriteria criteria, LocalDateTime now) {
        assert criteria != null && now != null : "the criteria and the time cannot be null";
        Number count = runner.query(connection, SQL_COUNT_OF_MEMBER, new ScalarHandler<Number>(),
                filter(memberId, criteria, now));
        return count == null ? 0 : count.longValue();
    }

    /**
     * Counts the bookings a member attends that match a criteria and come before a
     * booking in its order: the position of that booking in the list.
     *
     * @param connection open transaction connection.
     * @param memberId   id of the member.
     * @param criteria   filter and sort of the bookings.
     * @param now        current date and time, which tells the bookings that are done.
     * @param booking    the booking whose position is wanted.
     * @return how many bookings come before it.
     * @throws PersistenceException if the query fails.
     */
    @SneakyThrows
    public long countOfMemberBefore(Connection connection, long memberId, BookingCriteria criteria,
            LocalDateTime now, Booking booking) {
        assert criteria != null && now != null && booking != null : "the criteria, the time and the booking are needed";
        String column = column(criteria);
        String comparison = criteria.isAscending() ? "<" : ">";
        String before = "(" + column + comparison + "? OR (" + column + "=? AND b.id" + comparison + "?))";
        String value = TIME.format(switch (criteria.getSort()) {
            case START -> booking.getStart();
            case CREATED -> booking.getCreatedAt();
            case UPDATED -> booking.getUpdatedAt();
        });
        Object[] filter = filter(memberId, criteria, now);
        Object[] parameters = java.util.Arrays.copyOf(filter, filter.length + 3);
        parameters[filter.length] = value;
        parameters[filter.length + 1] = value;
        parameters[filter.length + 2] = booking.getId();
        Number count = runner.query(connection, SQL_COUNT_OF_MEMBER_BEFORE.replace("{before}", before),
                new ScalarHandler<Number>(), parameters);
        return count == null ? 0 : count.longValue();
    }

    /** The parameters of the filter, in the order of the queries. */
    private static Object[] filter(long memberId, BookingCriteria criteria, LocalDateTime now) {
        String kind = criteria.getKind().map(BookingKind::name).orElse("");
        String state = criteria.getState().name();
        String time = TIME.format(now);
        return new Object[] { memberId, kind, kind, state, state, time, state, time, state };
    }

    /** Builds the ORDER BY clause of the page query from the criteria. */
    private static String orderBy(BookingCriteria criteria) {
        String column = column(criteria);
        String direction = criteria.isAscending() ? " ASC" : " DESC";
        return column + direction + ", b.id" + direction;
    }

    /** The column of the sort of the criteria. */
    private static String column(BookingCriteria criteria) {
        return switch (criteria.getSort()) {
            case START -> "b.startsAt";
            case CREATED -> "b.createdAt";
            case UPDATED -> "b.updatedAt";
        };
    }

    private static ResultSetHandler<List<Booking>> rows() {
        return result -> {
            List<Booking> bookings = new ArrayList<>();
            while (result.next())
                bookings.add(map(result));
            return bookings;
        };
    }

    private static Booking map(ResultSet row) throws SQLException {
        Booking booking = new Booking();
        booking.setId(row.getLong("id"));
        booking.setVersion(row.getInt("version"));
        booking.setFacilityId(row.getLong("facilityId"));
        booking.setBookerId(row.getLong("bookerId"));
        booking.setKind(BookingKind.valueOf(row.getString("kind")));
        booking.setStatus(BookingStatus.valueOf(row.getString("status")));
        booking.setCreatedAt(LocalDateTime.parse(row.getString("createdAt")));
        booking.setUpdatedAt(LocalDateTime.parse(row.getString("updatedAt")));
        return booking;
    }
}
