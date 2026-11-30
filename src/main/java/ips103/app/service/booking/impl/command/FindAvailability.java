package ips103.app.service.booking.impl.command;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Booking;
import ips103.app.domain.entity.BookingAttendee;
import ips103.app.domain.entity.BookingSlot;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.validation.ValidationError;
import ips103.app.domain.validation.ValidationResult;
import ips103.app.domain.validation.booking.AttendeeFacts;
import ips103.app.domain.validation.booking.BookingFacts;
import ips103.app.domain.validation.booking.BookingPolicy;
import ips103.app.domain.validation.booking.SlotUse;
import ips103.app.domain.validation.booking.Stretch;
import ips103.app.domain.value.BookingKind;
import ips103.app.domain.value.BookingStatus;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.booking.BookingService.FacilityDay;
import ips103.app.service.booking.BookingService.HourSlot;
import ips103.app.service.booking.BookingService.Reason;
import ips103.app.service.booking.impl.command.utils.BookingFactsReader;

/**
 * Command that draws the day of every facility, hour by hour, as a member sees it
 * for a booking of a kind and its attendees: who is in each hour and the rules a
 * booking of it would break, as its first slot and after it.
 *
 * <p>Each hour is asked to the same rules that book, on a booking of that hour alone,
 * so what it shows free is what can be booked.
 */
@RequiresPermission(Permission.BOOK_FACILITY)
public final class FindAvailability implements Command<List<FacilityDay>>, RequiresSelf {

    /** The member who books, or empty to judge the hours for the club, with nobody attending. */
    private final Optional<Long> memberId;
    private final BookingKind kind;
    /** The other members chosen, without the member who books. */
    private final List<Long> attendeeIds;
    /** The booking being changed, which does not stand in its own way. */
    private final Optional<Long> ignoring;
    private final LocalDate day;
    private final Clock clock;

    /**
     * Creates the command.
     *
     * @param memberId    the member signed in.
     * @param kind        individual or group.
     * @param attendeeIds the other members chosen to attend with them, whose
     *                    bookings and passes also limit what can be booked.
     * @param ignoring    the booking whose attendees are being changed, left out so
     *                    it does not block its own hours nor its attendees; empty
     *                    for a new booking.
     * @param day         day to look at.
     * @param clock       clock that tells the current time.
     */
    public FindAvailability(long memberId, BookingKind kind, List<Long> attendeeIds, Optional<Long> ignoring,
            LocalDate day, Clock clock) {
        this(Optional.of(memberId), kind, attendeeIds, ignoring, day, clock);
    }

    private FindAvailability(Optional<Long> memberId, BookingKind kind, List<Long> attendeeIds,
            Optional<Long> ignoring, LocalDate day, Clock clock) {
        assert memberId != null && kind != null && day != null && clock != null
                : "the member, the kind, the day and the clock are needed";
        assert attendeeIds != null && ignoring != null : "the attendees cannot be null";
        this.memberId = memberId;
        this.kind = kind;
        this.attendeeIds = attendeeIds.stream().filter(id -> !memberId.equals(Optional.of(id))).distinct().toList();
        this.ignoring = ignoring;
        this.day = day;
        this.clock = clock;
    }

    /**
     * Judges the hours of a day for the club, not for a member: an individual booking
     * with nobody attending yet, so only the rules of the time and of the facilities
     * count. It is read by another command, inside its unit of work, never run on its
     * own: it has no member to be the owner of.
     *
     * @param day   day to look at.
     * @param clock clock that tells the current time.
     * @return the command.
     */
    public static FindAvailability forTheClub(LocalDate day, Clock clock) {
        return new FindAvailability(Optional.empty(), BookingKind.INDIVIDUAL, List.of(), Optional.empty(), day,
                clock);
    }

    /** {@inheritDoc} */
    @Override
    public Owner owner() {
        return Owner.fromMemberId(memberId.orElseThrow(() -> new IllegalStateException(
                "the availability for the club is read inside another command")));
    }

    /**
     * Reads what the attendees may do that day and the bookings of each facility, and
     * asks the rules hour by hour.
     *
     * @param work operations available during the command.
     * @return the facilities, each one with its day.
     */
    @Override
    public List<FacilityDay> execute(UnitOfWork work) {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime opens = day.atTime(BookingPolicy.OPENS);
        LocalDateTime closes = day.atTime(BookingPolicy.CLOSES);
        List<Long> everyone = new ArrayList<>();
        memberId.ifPresent(everyone::add);
        everyone.addAll(attendeeIds);
        long self = ignoring.orElse(0L);

        // Read members, bookings and pass coverage once, then judge payment per facility.
        List<BookingFactsReader.AttendeeDay> attendeeDays = new ArrayList<>();
        for (int index = 0; index < everyone.size(); index++)
            attendeeDays.add(BookingFactsReader.attendeeDuring(work, index, everyone.get(index), opens, closes, self));
        Optional<Booking> paidBooking = ignoring.flatMap(work.forBookings()::findById)
                .filter(Booking::isActive)
                .filter(booking -> memberId.filter(id -> id == booking.getBookerId()).isPresent());
        // A day the club does not open stops every facility, whoever attends.
        Stretch firstHour = new Stretch(opens, opens.plus(BookingPolicy.HOUR));
        List<Reason> closed = reasons(BookingPolicy.ON_AN_OPEN_DAY.check(firstHour), everyone);
        // A day whose first hour already ends beyond the horizon cannot be booked yet.
        List<Reason> tooFar = reasons(BookingPolicy.withinTheHorizonOf(now).check(firstHour), everyone);

        List<FacilityDay> days = new ArrayList<>();
        for (Facility facility : work.forFacilities().findAll()) {
            List<AttendeeFacts> attendees = attendeeDays.stream()
                    .map(attendee -> attendee.atFacility(facility.getId(), paidBooking)).toList();
            List<Reason> attendeeReasons = reasons(attendees.stream().map(BookingPolicy.CAN_ATTEND::check)
                    .reduce(ValidationResult.valid(), ValidationResult::addAll), everyone);
            List<Booking> bookings = work.forBookings().findActiveOfFacilityBetween(facility.getId(), opens, closes)
                    .stream().filter(booking -> booking.getId() != self).toList();
            List<HourSlot> hours = new ArrayList<>();
            for (LocalDateTime hour = opens; hour.isBefore(closes); hour = hour.plus(BookingPolicy.HOUR))
                hours.add(hourOf(facility, hour, now, bookings, attendees, everyone));
            // What stops the whole day of the facility comes first: the club closed, then
            // a day still too far ahead, then a facility no team looks after, then what
            // stops the attendees.
            List<Reason> dayReasons = new ArrayList<>(closed);
            dayReasons.addAll(tooFar);
            dayReasons.addAll(reasons(BookingPolicy.STAFFED.check(facility), everyone));
            dayReasons.addAll(attendeeReasons);
            days.add(new FacilityDay(facility, opens, closes, hours, List.copyOf(dayReasons)));
        }
        return days;
    }

    /**
     * One hour of a facility: who is there and the rules a booking of it alone breaks,
     * as its first slot and after it.
     */
    private HourSlot hourOf(Facility facility, LocalDateTime hour, LocalDateTime now, List<Booking> bookings,
            List<AttendeeFacts> attendees, List<Long> everyone) {
        LocalDateTime end = hour.plus(BookingPolicy.HOUR);
        Booking candidate = new Booking(ignoring.orElse(0L), 0, facility.getId(), memberId.orElse(0L), kind,
                BookingStatus.ACTIVE, now, now,
                new ArrayList<>(everyone.stream().map(id -> new BookingAttendee(0, 0, 0, id, 0)).toList()),
                new ArrayList<>(List.of(new BookingSlot(0, 0, 0, hour, end))));
        BookingFacts facts = new BookingFacts(candidate, now, Optional.of(facility), bookings,
                attendees.stream().map(attendee -> attendee.at(hour)).toList());
        SlotUse use = facts.slotUses().get(0);
        boolean yours = bookings.stream()
                .anyMatch(booking -> memberId.filter(booking.attendeeIds()::contains).isPresent()
                        && booking.overlaps(hour, end));
        return new HourSlot(hour, end, use.placesTaken(), use.heldByAGroup(), yours,
                reasons(BookingPolicy.AN_HOUR_AS_THE_FIRST.check(facts), everyone),
                reasons(BookingPolicy.AN_HOUR_AFTER_THE_FIRST.check(facts), everyone));
    }

    /**
     * The broken rules as reasons, each once: a rule about another attendee says who.
     *
     * @param result   the rules broken.
     * @param everyone the attendees, in the order the rules point at them.
     * @return the reasons.
     */
    private List<Reason> reasons(ValidationResult result, List<Long> everyone) {
        return result.errors().stream().map(error -> new Reason(error.code(), attendeeOf(error, everyone)))
                .distinct().toList();
    }

    /** The other attendee a rule points at, if it points at one who is not the member. */
    private Optional<Long> attendeeOf(ValidationError error, List<Long> everyone) {
        String prefix = "attendees[";
        if (!error.property().startsWith(prefix))
            return Optional.empty();
        int index = Integer.parseInt(error.property().substring(prefix.length(), error.property().length() - 1));
        return index > 0 && index < everyone.size() ? Optional.of(everyone.get(index)) : Optional.empty();
    }
}
