package ips103.app.persistence.sql.impl;

import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Booking;
import ips103.app.domain.value.BookingCriteria;
import ips103.app.domain.value.Page;
import ips103.app.domain.entity.BookingAttendee;
import ips103.app.domain.entity.BookingSlot;
import ips103.app.persistence.Bookings;
import ips103.app.persistence.sql.impl.gateway.BookingAttendeeGateway;
import ips103.app.persistence.sql.impl.gateway.BookingGateway;
import ips103.app.persistence.sql.impl.gateway.BookingSlotGateway;

/**
 * SQL repository of the bookings and their attendees, within the transaction of
 * its connection.
 */
public final class SqlBookings implements Bookings {
    private final Connection connection;
    private final BookingGateway bookings = new BookingGateway();
    private final BookingAttendeeGateway attendees = new BookingAttendeeGateway();
    private final BookingSlotGateway slots = new BookingSlotGateway();

    /**
     * Creates the repository.
     *
     * @param connection open transaction connection.
     */
    public SqlBookings(Connection connection) {
        assert connection != null : "connection cannot be null";
        this.connection = connection;
    }

    /** {@inheritDoc} */
    @Override
    public Booking save(Booking booking) {
        bookings.insert(connection, booking);
        insertAttendees(booking);
        for (BookingSlot slot : booking.getSlots()) {
            slot.setBookingId(booking.getId());
            slots.insert(connection, slot);
        }
        return booking;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Booking> findById(long id) {
        return bookings.findById(connection, id).map(this::withAttendees);
    }

    /** {@inheritDoc} */
    @Override
    public List<Booking> findActiveOverlapping(long facilityId, LocalDateTime from, LocalDateTime to) {
        return withAttendees(bookings.findActiveOverlapping(connection, facilityId, from, to));
    }

    /** {@inheritDoc} */
    @Override
    public List<Booking> findActiveOfFacilityBetween(long facilityId, LocalDateTime from, LocalDateTime to) {
        return withAttendees(bookings.findActiveOfFacilityBetween(connection, facilityId, from, to));
    }

    /** {@inheritDoc} */
    @Override
    public List<Booking> findOfMember(long memberId) {
        return withAttendees(bookings.findOfMember(connection, memberId));
    }

    /** {@inheritDoc} */
    @Override
    public List<Booking> findActiveOfMemberBetween(long memberId, LocalDateTime from, LocalDateTime to) {
        return withAttendees(bookings.findActiveOfMemberBetween(connection, memberId, from, to));
    }

    /** {@inheritDoc} */
    @Override
    public long countOfMemberBefore(long memberId, BookingCriteria criteria, LocalDateTime now, Booking booking) {
        return bookings.countOfMemberBefore(connection, memberId, criteria, now, booking);
    }

    /** {@inheritDoc} */
    @Override
    public Page<Booking> findPageOfMember(long memberId, BookingCriteria criteria, LocalDateTime now, int page,
            int size) {
        assert page >= 0 && size > 0 : "the page starts at 0 and holds at least one booking";
        long total = bookings.countOfMember(connection, memberId, criteria, now);
        List<Booking> content = withAttendees(
                bookings.findPageOfMember(connection, memberId, criteria, now, page * size, size));
        return new Page<>(content, page, size, total);
    }

    /** {@inheritDoc} */
    @Override
    public void update(Booking booking) {
        bookings.update(connection, booking);
        attendees.deleteByBooking(connection, booking.getId());
        insertAttendees(booking);
    }

    private void insertAttendees(Booking booking) {
        for (BookingAttendee attendee : booking.getAttendees()) {
            attendee.setBookingId(booking.getId());
            attendees.insert(connection, attendee);
        }
    }

    private List<Booking> withAttendees(List<Booking> found) {
        return found.stream().map(this::withAttendees).toList();
    }

    /** The whole booking: its attendees and its slots. */
    private Booking withAttendees(Booking booking) {
        booking.setAttendees(new ArrayList<>(attendees.findByBooking(connection, booking.getId())));
        booking.setSlots(new ArrayList<>(slots.findByBooking(connection, booking.getId())));
        return booking;
    }
}
