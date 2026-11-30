package ips103.app.service.booking.impl.command.utils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import ips103.app.domain.entity.Booking;
import ips103.app.domain.entity.Member;
import ips103.app.domain.validation.booking.AttendeeFacts;
import ips103.app.domain.validation.booking.BookingFacts;
import ips103.app.domain.validation.booking.BookingPolicy;
import ips103.app.domain.validation.booking.ChangeFacts;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;

/**
 * Reads what the rules of the bookings look at. It is the only place the rules get
 * their facts from: the rules themselves read nothing, so they stay pure and the
 * same facts serve every rule that needs them.
 */
public final class BookingFactsReader {

    private BookingFactsReader() {
    }

    /**
     * The facts of a booking about to be made: its facility, the bookings that hold
     * the facility then, and every attendee.
     *
     * @param work    operations available during the command.
     * @param booking the booking as it would be.
     * @param now     current date and time.
     * @return the facts {@link BookingPolicy#TO_BOOK} looks at.
     */
    public static BookingFacts toBook(UnitOfWork work, Booking booking, LocalDateTime now) {
        // A booking without hours has nothing around it to read: the rules refuse it
        // for that before they look at anything else.
        if (booking.getSlots().isEmpty())
            return new BookingFacts(booking, now, work.forFacilities().findById(booking.getFacilityId()), List.of(),
                    List.of());
        return new BookingFacts(booking, now, work.forFacilities().findById(booking.getFacilityId()),
                work.forBookings().findActiveOverlapping(booking.getFacilityId(), booking.getStart(), booking.getEnd()),
                attendees(work, booking, booking.attendeeIds(), booking.attendeeIds()));
    }

    /**
     * The facts of a booking whose attendees change: the booking with its new
     * attendees, and the facts of the ones who join.
     *
     * @param work      operations available during the command.
     * @param candidate the booking with its new attendees.
     * @param joining   the members who join.
     * @param now       current date and time.
     * @return the facts {@link BookingPolicy#TO_CHANGE_ATTENDEES} looks at.
     */
    public static BookingFacts toChangeAttendees(UnitOfWork work, Booking candidate, List<Long> joining,
            LocalDateTime now) {
        return new BookingFacts(candidate, now, work.forFacilities().findById(candidate.getFacilityId()), List.of(),
                attendees(work, candidate, joining, candidate.attendeeIds()));
    }

    /**
     * The facts of a change of a booking. A booking that does not exist has no facts
     * to check: that is refused here.
     *
     * @param work      operations available during the command.
     * @param bookingId the booking to change.
     * @param memberId  the member who wants to change it.
     * @param version   the version they read.
     * @param now       current date and time.
     * @return the facts {@link BookingPolicy#TO_CHANGE} looks at.
     * @throws BusinessException if the booking does not exist.
     */
    public static ChangeFacts toChange(UnitOfWork work, long bookingId, long memberId, int version,
            LocalDateTime now) throws BusinessException {
        Booking booking = BusinessChecks.requirePresent(work.forBookings().findById(bookingId), "bookingId",
                "booking.missing");
        return new ChangeFacts(booking, memberId, version, now);
    }

    /**
     * The facts of an attendee: who they are, whether they can pay, and their active
     * bookings that start near the one they would attend.
     *
     * @param work     operations available during the command.
     * @param index    their position among all the attendees.
     * @param memberId the member.
     * @param facilityId the booked facility, whose passes alone can pay.
     * @param start    when the booking they would attend starts.
     * @param bookingId the booking they would attend, 0 while it is not made.
     * @return the facts of the attendee.
     */
    public static AttendeeFacts attendee(UnitOfWork work, int index, long memberId, long facilityId, LocalDateTime start,
            long bookingId) {
        Optional<Member> member = work.forMembers().findById(memberId);
        return new AttendeeFacts(index, memberId, member,
                !work.forPasses().findWithUsesOf(memberId, facilityId).isEmpty(),
                work.forBookings().findActiveOfMemberBetween(memberId, start.minus(BookingPolicy.MINIMUM_GAP),
                        start.plus(BookingPolicy.MINIMUM_GAP)),
                start, bookingId, findable(work, member));
    }

    /**
     * The facts of an attendee for any booking that starts during a stretch, such as
     * the hours of a day: their active bookings near any of those starts.
     *
     * @param work      operations available during the command.
     * @param index     their position among all the attendees.
     * @param memberId  the member.
     * @param from      the earliest start looked at, which the facts start at.
     * @param to        the latest start looked at.
     * @param bookingId the booking they would attend, 0 while it is not made.
     * @return shared day facts and the facilities their available passes cover.
     */
    public static AttendeeDay attendeeDuring(UnitOfWork work, int index, long memberId, LocalDateTime from,
            LocalDateTime to, long bookingId) {
        Optional<Member> member = work.forMembers().findById(memberId);
        AttendeeFacts facts = new AttendeeFacts(index, memberId, member, false,
                work.forBookings().findActiveOfMemberBetween(memberId, from.minus(BookingPolicy.MINIMUM_GAP),
                        to.plus(BookingPolicy.MINIMUM_GAP)),
                from, bookingId, findable(work, member));
        Set<Long> facilities = work.forPasses().findWithUsesOf(memberId).stream()
                .map(pass -> pass.getFacilityId()).collect(Collectors.toSet());
        return new AttendeeDay(facts, facilities);
    }

    /** Reads are shared across facilities; only payment eligibility changes between them. */
    public record AttendeeDay(AttendeeFacts facts, Set<Long> facilitiesWithUses) {
        public AttendeeDay { facilitiesWithUses = Set.copyOf(facilitiesWithUses); }

        /** Existing attendees already paid for the booking being edited at its facility. */
        public AttendeeFacts atFacility(long facilityId, Optional<Booking> paidBooking) {
            boolean paid = paidBooking.filter(booking -> booking.getFacilityId() == facilityId
                    && booking.attendeeIds().contains(facts.memberId())).isPresent();
            return new AttendeeFacts(facts.index(), facts.memberId(), facts.member(),
                    facilitiesWithUses.contains(facilityId) || paid, facts.theirBookings(), facts.start(), facts.bookingId(),
                    facts.findable());
        }
    }

    /** Whether others may add the member: one who does not exist has nothing to object to. */
    private static boolean findable(UnitOfWork work, Optional<Member> member) {
        return member.map(found -> work.forPeople().isFindable(found.getPersonId())).orElse(true);
    }

    /** The facts of some attendees, each pointed at by their place among all of them. */
    private static List<AttendeeFacts> attendees(UnitOfWork work, Booking booking, List<Long> checked,
            List<Long> all) {
        List<AttendeeFacts> facts = new ArrayList<>();
        for (long memberId : checked)
            facts.add(attendee(work, all.indexOf(memberId), memberId, booking.getFacilityId(), booking.getStart(), booking.getId()));
        return facts;
    }
}
