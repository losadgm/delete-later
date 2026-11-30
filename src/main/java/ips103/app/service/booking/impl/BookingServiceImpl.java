package ips103.app.service.booking.impl;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Booking;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.value.BookingCriteria;
import ips103.app.domain.validation.booking.Stretch;
import ips103.app.domain.value.BookingKind;
import ips103.app.domain.value.Page;
import ips103.app.service.CommandExecutor;
import ips103.app.service.auth.session.Session;
import ips103.app.service.booking.BookingService;
import ips103.app.service.booking.impl.command.BookFacility;
import ips103.app.service.booking.impl.command.CheckBooking;
import ips103.app.service.booking.impl.command.CountUsesLeft;
import ips103.app.service.booking.impl.command.FindAvailability;
import ips103.app.service.booking.impl.command.FindPageOfMyBooking;
import ips103.app.service.booking.impl.command.FindPageOfMyBookings;
import ips103.app.service.booking.impl.command.HasActiveMembership;
import ips103.app.service.booking.impl.command.ListBookableFacilities;
import ips103.app.service.booking.impl.command.ListBookableMembers;
import ips103.app.service.booking.impl.command.ListMyBookings;
import ips103.app.service.exceptions.BusinessException;

/**
 * Service of the bookings of the facilities.
 */
public final class BookingServiceImpl implements BookingService {
    private final CommandExecutor cx;
    private final Clock clock;
    private final Session session;

    /**
     * Creates the service.
     *
     * @param cx      executor of the commands.
     * @param clock   clock that tells the current time.
     * @param session session of the member who books, who always finds themselves.
     */
    public BookingServiceImpl(CommandExecutor cx, Clock clock, Session session) {
        assert cx != null && clock != null && session != null : "the dependencies cannot be null";
        this.cx = cx;
        this.clock = clock;
        this.session = session;
    }

    /** {@inheritDoc} */
    @Override
    public List<Facility> listFacilities() throws BusinessException {
        return cx.execute(new ListBookableFacilities());
    }

    /** {@inheritDoc} */
    @Override
    public List<BookableMember> listMembers() throws BusinessException {
        return cx.execute(new ListBookableMembers(session));
    }

    /** {@inheritDoc} */
    @Override
    public List<FacilityDay> availability(long memberId, LocalDate day, BookingKind kind, List<Long> attendeeIds,
            Optional<Long> ignoring) throws BusinessException {
        return cx.execute(new FindAvailability(memberId, kind, attendeeIds, ignoring, day, clock));
    }

    /** {@inheritDoc} */
    @Override
    public boolean hasActiveMembership(long memberId) throws BusinessException {
        return cx.execute(new HasActiveMembership(memberId));
    }

    /** {@inheritDoc} */
    @Override
    public int usesLeft(long memberId) throws BusinessException {
        return cx.execute(new CountUsesLeft(memberId));
    }

    @Override
    public int usesLeft(long memberId, long facilityId) throws BusinessException {
        return cx.execute(new CountUsesLeft(memberId, facilityId));
    }

    /** {@inheritDoc} */
    @Override
    public void check(long bookerId, long facilityId, BookingKind kind, List<Stretch> slots,
            List<Long> attendeeIds) throws BusinessException {
        cx.execute(new CheckBooking(bookerId, facilityId, kind, slots, attendeeIds, clock));
    }

    /** {@inheritDoc} */
    @Override
    public Booking book(long bookerId, long facilityId, BookingKind kind, List<Stretch> slots,
            List<Long> attendeeIds) throws BusinessException {
        return cx.execute(new BookFacility(bookerId, facilityId, kind, slots, attendeeIds, clock));
    }

    /** {@inheritDoc} */
    @Override
    public List<Booking> myBookings(long memberId) throws BusinessException {
        return cx.execute(new ListMyBookings(memberId));
    }

    /** {@inheritDoc} */
    @Override
    public Page<BookingSummary> pageOfMyBookings(long memberId, BookingCriteria criteria, int page, int size)
            throws BusinessException {
        return cx.execute(new FindPageOfMyBookings(memberId, criteria, page, size, clock));
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Integer> pageOfMyBooking(long memberId, BookingCriteria criteria, long bookingId, int size)
            throws BusinessException {
        return cx.execute(new FindPageOfMyBooking(memberId, criteria, bookingId, size, clock));
    }
}
