package ips103.app.persistence.memory;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

import ips103.app.domain.entity.Booking;
import ips103.app.domain.value.BookingCriteria;
import ips103.app.domain.value.Page;
import ips103.app.domain.entity.BookingAttendee;
import ips103.app.domain.entity.BookingSlot;
import ips103.app.persistence.Bookings;
import ips103.app.service.exceptions.UnexpectedException;

/**
 * In-memory implementation of the {@link Bookings} port.
 */
public final class InMemoryBookings implements Bookings {
    private static final Comparator<Booking> BY_START = Comparator.comparing(Booking::getStart)
            .thenComparingLong(Booking::getId);

    private final Map<Long, Booking> byId = new LinkedHashMap<>();
    private long nextId = 1;
    private long nextAttendeeId = 1;
    private long nextSlotId = 1;

    /** {@inheritDoc} */
    @Override
    public Booking save(Booking booking) {
        booking.setId(nextId++);
        booking.setVersion(1);
        numberAttendees(booking);
        for (BookingSlot slot : booking.getSlots()) {
            slot.setBookingId(booking.getId());
            slot.setId(nextSlotId++);
            slot.setVersion(1);
        }
        byId.put(booking.getId(), copy(booking));
        return booking;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Booking> findById(long id) {
        return Optional.ofNullable(byId.get(id)).map(InMemoryBookings::copy);
    }

    /** {@inheritDoc} */
    @Override
    public List<Booking> findActiveOverlapping(long facilityId, LocalDateTime from, LocalDateTime to) {
        return find(booking -> booking.isActive() && booking.getFacilityId() == facilityId
                && booking.overlaps(from, to), BY_START);
    }

    /** {@inheritDoc} */
    @Override
    public List<Booking> findActiveOfFacilityBetween(long facilityId, LocalDateTime from, LocalDateTime to) {
        return find(booking -> booking.isActive() && booking.getFacilityId() == facilityId
                && !booking.getStart().isBefore(from) && booking.getStart().isBefore(to), BY_START);
    }

    /** {@inheritDoc} */
    @Override
    public List<Booking> findOfMember(long memberId) {
        return find(booking -> booking.attendeeIds().contains(memberId), BY_START.reversed());
    }

    /** {@inheritDoc} */
    @Override
    public long countOfMemberBefore(long memberId, BookingCriteria criteria, LocalDateTime now, Booking booking) {
        List<Booking> all = findPageOfMember(memberId, criteria, now, 0, Integer.MAX_VALUE).getContent();
        return all.stream().takeWhile(other -> other.getId() != booking.getId()).count();
    }

    /** {@inheritDoc} */
    @Override
    public Page<Booking> findPageOfMember(long memberId, BookingCriteria criteria, LocalDateTime now, int page,
            int size) {
        Comparator<Booking> column = switch (criteria.getSort()) {
            case START -> Comparator.comparing(Booking::getStart);
            case CREATED -> Comparator.comparing(Booking::getCreatedAt);
            case UPDATED -> Comparator.comparing(Booking::getUpdatedAt);
        };
        Comparator<Booking> order = column.thenComparingLong(Booking::getId);
        List<Booking> matching = find(booking -> booking.attendeeIds().contains(memberId)
                && criteria.matches(booking, now), criteria.isAscending() ? order : order.reversed());
        List<Booking> content = matching.stream().skip((long) page * size).limit(size).toList();
        return new Page<>(content, page, size, matching.size());
    }

    /** {@inheritDoc} */
    @Override
    public List<Booking> findActiveOfMemberBetween(long memberId, LocalDateTime from, LocalDateTime to) {
        return find(booking -> booking.isActive() && booking.attendeeIds().contains(memberId)
                && booking.getStart().isAfter(from) && booking.getStart().isBefore(to), BY_START);
    }

    /** {@inheritDoc} */
    @Override
    public void update(Booking booking) {
        Booking stored = byId.get(booking.getId());
        if (stored == null || stored.getVersion() != booking.getVersion())
            throw new UnexpectedException("Booking " + booking.getId() + " changed since it was read");
        booking.setVersion(booking.getVersion() + 1);
        numberAttendees(booking);
        byId.put(booking.getId(), copy(booking));
    }

    /** Number of stored bookings, active or not. */
    public int count() {
        return byId.size();
    }

    Map<Long, Booking> snapshot() {
        Map<Long, Booking> copies = new LinkedHashMap<>();
        byId.forEach((id, booking) -> copies.put(id, copy(booking)));
        return copies;
    }

    void restore(Map<Long, Booking> state) {
        byId.clear();
        byId.putAll(state);
    }

    private List<Booking> find(Predicate<Booking> wanted, Comparator<Booking> order) {
        return byId.values().stream().filter(wanted).sorted(order).map(InMemoryBookings::copy).toList();
    }

    private void numberAttendees(Booking booking) {
        for (BookingAttendee attendee : booking.getAttendees()) {
            attendee.setBookingId(booking.getId());
            attendee.setId(nextAttendeeId++);
            attendee.setVersion(1);
        }
    }

    private static Booking copy(Booking booking) {
        List<BookingAttendee> attendees = new ArrayList<>();
        for (BookingAttendee attendee : booking.getAttendees())
            attendees.add(new BookingAttendee(attendee.getId(), attendee.getVersion(), attendee.getBookingId(),
                    attendee.getMemberId(), attendee.getPassId()));
        List<BookingSlot> slots = new ArrayList<>();
        for (BookingSlot slot : booking.getSlots())
            slots.add(new BookingSlot(slot.getId(), slot.getVersion(), slot.getBookingId(), slot.getStart(),
                    slot.getEnd()));
        return new Booking(booking.getId(), booking.getVersion(), booking.getFacilityId(), booking.getBookerId(),
                booking.getKind(), booking.getStatus(), booking.getCreatedAt(), booking.getUpdatedAt(), attendees,
                slots);
    }
}
