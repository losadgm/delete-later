package ips103.app.persistence.sql.impl;

import ips103.app.domain.value.MemberCategory;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.Booking;
import ips103.app.domain.entity.BookingAttendee;
import ips103.app.domain.entity.BookingSlot;
import ips103.app.domain.entity.Member;
import ips103.app.domain.entity.Pass;
import ips103.app.domain.value.BookingKind;
import ips103.app.domain.value.Page;
import ips103.app.domain.value.BookingCriteria;
import ips103.app.domain.value.BookingStatus;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.utils.Database;

/**
 * Integration tests of the passes and the bookings against the database.
 */
class SqlBookingsTest {
    private static final LocalDateTime TEN = LocalDateTime.of(2026, 11, 10, 10, 0);

    private Connection connection;
    private SqlBookings bookings;
    private SqlPasses passes;
    private SqlMembers members;
    private long facilityId;
    private long ana;
    private long bea;

    @BeforeEach
    void createTheDatabase() throws SQLException {
        Database database = new Database();
        database.createDatabase();
        database.loadData();
        connection = database.getConnection();
        bookings = new SqlBookings(connection);
        passes = new SqlPasses(connection);
        members = new SqlMembers(connection);
        ana = members.save(member("12345678Z", "Ana", "Zapata")).getId();
        bea = members.save(member("11111111H", "Bea", "Alonso")).getId();
        try (Statement statement = connection.createStatement();
                var result = statement.executeQuery("SELECT MIN(id) FROM Facilities")) {
            result.next();
            facilityId = result.getLong(1);
        }
    }

    @AfterEach
    void closeTheConnection() throws Exception {
        if (connection != null)
            connection.close();
    }

    @Test
    void savesABookingWithItsAttendeesAndReadsItBack() {
        long anaPass = pass(ana, 10, LocalDate.of(2026, 1, 1)).getId();
        long beaPass = pass(bea, 5, LocalDate.of(2026, 1, 1)).getId();
        Booking saved = bookings.save(booking(ana, TEN, TEN.plusHours(2), BookingKind.GROUP,
                attendee(ana, anaPass), attendee(bea, beaPass)));

        Booking found = bookings.findById(saved.getId()).orElseThrow();

        assertEquals(1, found.getVersion());
        assertEquals(TEN, found.getStart());
        assertEquals(TEN.plusHours(2), found.getEnd());
        assertEquals(BookingKind.GROUP, found.getKind());
        assertEquals(List.of(ana, bea), found.attendeeIds());
        assertEquals(beaPass, found.getAttendees().get(1).getPassId(), "the pass of each use is kept");
    }

    @Test
    void savesHoursApartAndFindsTheBookingOnlyInItsHours() {
        long anaPass = pass(ana, 10, LocalDate.of(2026, 1, 1)).getId();
        Booking apart = booking(ana, TEN, TEN.plusHours(1), BookingKind.INDIVIDUAL, attendee(ana, anaPass));
        apart.getSlots().add(new BookingSlot(0, 0, 0, TEN.plusHours(5), TEN.plusHours(6)));
        bookings.save(apart);

        Booking found = bookings.findById(apart.getId()).orElseThrow();
        assertEquals(List.of(TEN, TEN.plusHours(5)),
                found.orderedSlots().stream().map(BookingSlot::getStart).toList(), "both hours come back");
        assertEquals(TEN, found.getStart(), "the booking starts with its first hour");
        assertEquals(1, bookings.findActiveOverlapping(facilityId, TEN.plusHours(5), TEN.plusHours(6)).size());
        assertTrue(bookings.findActiveOverlapping(facilityId, TEN.plusHours(2), TEN.plusHours(4)).isEmpty(),
                "the hours between its slots are not the booking's");
    }

    @Test
    void findsTheBookingsThatShareTimeButNotThoseThatOnlyTouch() {
        long anaPass = pass(ana, 10, LocalDate.of(2026, 1, 1)).getId();
        bookings.save(booking(ana, TEN, TEN.plusHours(1), BookingKind.INDIVIDUAL, attendee(ana, anaPass)));

        assertEquals(1, bookings.findActiveOverlapping(facilityId, TEN.plusMinutes(30), TEN.plusHours(2)).size());
        assertTrue(bookings.findActiveOverlapping(facilityId, TEN.plusHours(1), TEN.plusHours(2)).isEmpty(),
                "a booking that starts when the other ends does not overlap");
        assertTrue(bookings.findActiveOverlapping(facilityId, TEN.minusHours(1), TEN).isEmpty());
    }

    @Test
    void replacesTheAttendeesAndTheStatusOfABooking() {
        long anaPass = pass(ana, 10, LocalDate.of(2026, 1, 1)).getId();
        long beaPass = pass(bea, 5, LocalDate.of(2026, 1, 1)).getId();
        Booking booking = bookings.save(booking(ana, TEN, TEN.plusHours(1), BookingKind.GROUP,
                attendee(ana, anaPass), attendee(bea, beaPass)));
        Booking stale = bookings.findById(booking.getId()).orElseThrow();

        booking.setAttendees(new ArrayList<>(List.of(attendee(ana, anaPass))));
        booking.setStatus(BookingStatus.CANCELLED);
        bookings.update(booking);

        Booking found = bookings.findById(booking.getId()).orElseThrow();
        assertEquals(List.of(ana), found.attendeeIds());
        assertEquals(BookingStatus.CANCELLED, found.getStatus());
        assertEquals(2, found.getVersion());
        assertTrue(bookings.findActiveOverlapping(facilityId, TEN, TEN.plusHours(1)).isEmpty(),
                "a cancelled booking no longer holds the facility");
        assertThrows(PersistenceException.class, () -> bookings.update(stale),
                "a booking that changed since it was read is not overwritten");
    }

    @Test
    void readsThePassesBoughtWithinSomeDaysWithTheirPrice() {
        pass(ana, 5, LocalDate.of(2026, 10, 31));
        Pass first = pass(ana, 10, LocalDate.of(2026, 11, 1));
        Pass last = pass(bea, 15, LocalDate.of(2026, 11, 7));
        pass(bea, 5, LocalDate.of(2026, 11, 8));

        List<Pass> bought = passes.findPurchasedBetween(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 7));

        assertEquals(List.of(first.getId(), last.getId()), bought.stream().map(Pass::getId).toList(),
                "both ends are included");
        assertEquals(List.of(10, 15), bought.stream().map(Pass::getUsesBought).toList());
    }

    @Test
    void readsThePassesWithUsesLeftOldestFirst() {
        Pass newer = pass(ana, 5, LocalDate.of(2026, 3, 1));
        Pass older = pass(ana, 10, LocalDate.of(2026, 1, 1));
        Pass empty = pass(ana, 5, LocalDate.of(2025, 1, 1));
        empty.setUsesLeft(0);
        passes.update(empty);

        assertEquals(List.of(older.getId(), newer.getId()),
                passes.findWithUsesOf(ana).stream().map(Pass::getId).toList());
        assertEquals(15, passes.usesLeftOf(ana));
        assertEquals(0, passes.usesLeftOf(bea));
    }

    @Test
    void pagesTheBookingsOfAMemberFilteredAndSortedAsTheCriteriaSays() {
        long anaPass = pass(ana, 15, LocalDate.of(2026, 1, 1)).getId();
        long beaPass = pass(bea, 15, LocalDate.of(2026, 1, 1)).getId();
        Booking past = bookings.save(booking(ana, TEN.minusDays(5), TEN.minusDays(5).plusHours(1),
                BookingKind.INDIVIDUAL, attendee(ana, anaPass)));
        Booking group = bookings.save(booking(ana, TEN.plusDays(1), TEN.plusDays(1).plusHours(1), BookingKind.GROUP,
                attendee(ana, anaPass), attendee(bea, beaPass)));
        Booking cancelled = bookings.save(booking(ana, TEN.plusDays(3), TEN.plusDays(3).plusHours(1),
                BookingKind.INDIVIDUAL, attendee(ana, anaPass)));
        cancelled.setStatus(BookingStatus.CANCELLED);
        cancelled.setUpdatedAt(TEN.plusDays(2));
        bookings.update(cancelled);
        bookings.save(booking(bea, TEN.plusDays(4), TEN.plusDays(4).plusHours(1), BookingKind.INDIVIDUAL,
                attendee(bea, beaPass)));

        BookingCriteria any = new BookingCriteria();
        Page<Booking> first = bookings.findPageOfMember(ana, any, TEN, 0, 2);
        assertEquals(3, first.getTotalElements(), "only the bookings ana attends");
        assertEquals(List.of(cancelled.getId(), group.getId()), ids(first), "the latest start first");
        assertEquals(List.of(past.getId()), ids(bookings.findPageOfMember(ana, any, TEN, 1, 2)));

        assertEquals(List.of(group.getId()), ids(bookings.findPageOfMember(ana,
                new BookingCriteria(Optional.of(BookingKind.GROUP), BookingCriteria.State.ANY,
                        BookingCriteria.SortableColumns.START, false), TEN, 0, 10)));
        assertEquals(List.of(group.getId()), ids(bookings.findPageOfMember(ana,
                state(BookingCriteria.State.ACTIVE), TEN, 0, 10)), "active and still to come");
        assertEquals(List.of(past.getId()), ids(bookings.findPageOfMember(ana,
                state(BookingCriteria.State.DONE), TEN, 0, 10)), "active and started");
        assertEquals(List.of(cancelled.getId()), ids(bookings.findPageOfMember(ana,
                state(BookingCriteria.State.CANCELLED), TEN, 0, 10)));

        assertEquals(List.of(past.getId(), group.getId(), cancelled.getId()), ids(bookings.findPageOfMember(ana,
                new BookingCriteria(Optional.empty(), BookingCriteria.State.ANY,
                        BookingCriteria.SortableColumns.UPDATED, true), TEN, 0, 10)),
                "by the last change, the oldest first: the cancelled one changed last");
        assertEquals(TEN.plusDays(2), bookings.findById(cancelled.getId()).orElseThrow().getUpdatedAt(),
                "the time of the change is saved");
    }

    private static BookingCriteria state(BookingCriteria.State state) {
        return new BookingCriteria(Optional.empty(), state, BookingCriteria.SortableColumns.START, false);
    }

    private static List<Long> ids(Page<Booking> page) {
        return page.getContent().stream().map(Booking::getId).toList();
    }

    @Test
    void readsWhetherAMembershipIsActive() throws SQLException {
        assertTrue(members.findById(ana).orElseThrow().isActive(), "a new membership is active");
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("UPDATE Members SET active = 0 WHERE id = " + ana);
            assertThrows(SQLException.class, () -> statement.executeUpdate("UPDATE Members SET active = 2"),
                    "the flag is 0 or 1");
        }
        assertFalse(members.findById(ana).orElseThrow().isActive());
    }

    private Pass pass(long memberId, int uses, LocalDate purchasedOn) {
        return passes.save(new Pass(0, 0, memberId, uses, uses, purchasedOn, null, null, facilityId));
    }

    /** A booking of the hours from a start to an end, one slot each. */
    private Booking booking(long bookerId, LocalDateTime start, LocalDateTime end, BookingKind kind,
            BookingAttendee... attendees) {
        List<BookingSlot> slots = new ArrayList<>();
        for (LocalDateTime hour = start; hour.isBefore(end); hour = hour.plusHours(1))
            slots.add(new BookingSlot(0, 0, 0, hour, hour.plusHours(1)));
        return new Booking(0, 0, facilityId, bookerId, kind, BookingStatus.ACTIVE, start.minusDays(1),
                start.minusDays(1), new ArrayList<>(List.of(attendees)), slots);
    }

    private static BookingAttendee attendee(long memberId, long passId) {
        return new BookingAttendee(0, 0, 0, memberId, passId);
    }

    private static Member member(String nif, String name, String surname) {
        return new Member(0, 0, 0, 0, nif, name, surname, name.toLowerCase() + "@example.com", "Street 1", "", true, MemberCategory.STANDARD, false);
    }
}
