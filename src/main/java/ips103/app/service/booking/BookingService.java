package ips103.app.service.booking;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import ips103.app.domain.entity.Booking;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.validation.booking.BookingPolicy;
import ips103.app.domain.validation.booking.Stretch;
import ips103.app.domain.value.BookingCriteria;
import ips103.app.domain.value.BookingKind;
import ips103.app.domain.value.Page;
import ips103.app.service.exceptions.BusinessException;

/**
 * Use cases of a member who books the facilities.
 */
public interface BookingService {

    /**
     * Lists the facilities that can be booked.
     *
     * @return the facilities.
     * @throws BusinessException if the session may not book.
     */
    List<Facility> listFacilities() throws BusinessException;

    /**
     * Lists the members who can attend a booking.
     *
     * @return the members, by surname and name.
     * @throws BusinessException if the session may not book.
     */
    List<BookableMember> listMembers() throws BusinessException;

    /**
     * Draws the day of every facility, hour by hour, for an individual booking of the
     * member alone.
     *
     * @param memberId the member signed in.
     * @param day      day to look at.
     * @return the facilities, each one with its day.
     * @throws BusinessException if the session is not that member.
     */
    default List<FacilityDay> availability(long memberId, LocalDate day) throws BusinessException {
        return availability(memberId, day, BookingKind.INDIVIDUAL, List.of());
    }

    /**
     * Draws the day of every facility, hour by hour, for a booking of a kind and its
     * attendees: what the facilities allow, an individual booking sharing them and a
     * group needing them empty, and what the member and the other attendees allow,
     * each reason telling whose it is.
     *
     * @param memberId    the member signed in.
     * @param day         day to look at.
     * @param kind        individual or group.
     * @param attendeeIds the other members chosen to attend; empty for the member
     *                    alone.
     * @return the facilities, each one with its day.
     * @throws BusinessException if the session is not that member.
     */
    default List<FacilityDay> availability(long memberId, LocalDate day, BookingKind kind, List<Long> attendeeIds)
            throws BusinessException {
        return availability(memberId, day, kind, attendeeIds, Optional.empty());
    }

    /**
     * Draws the day of every facility while the attendees of one of its bookings
     * change: that booking is left out, so it does not stand in the way of its own
     * hours nor of the 24 hours of its attendees.
     *
     * @param memberId    the member signed in.
     * @param day         day to look at.
     * @param kind        individual or group.
     * @param attendeeIds the other members chosen to attend.
     * @param ignoring    the booking being changed; empty for a new booking.
     * @return the facilities, each one with its day.
     * @throws BusinessException if the session is not that member.
     */
    List<FacilityDay> availability(long memberId, LocalDate day, BookingKind kind, List<Long> attendeeIds,
            Optional<Long> ignoring) throws BusinessException;

    /**
     * Tells whether the membership of a member is active, which booking needs.
     *
     * @param memberId the member signed in.
     * @return {@code true} if it is active.
     * @throws BusinessException if the session is not that member.
     */
    boolean hasActiveMembership(long memberId) throws BusinessException;

    /**
     * Counts the uses a member has left on their passes.
     *
     * @param memberId the member signed in.
     * @return the uses left.
     * @throws BusinessException if the session is not that member.
     */
    int usesLeft(long memberId) throws BusinessException;

    /** Remaining uses of the signed-in member for one existing facility. */
    int usesLeft(long memberId, long facilityId) throws BusinessException;

    /**
     * Checks whether a booking can be made, with every rule booking checks, without
     * making it.
     *
     * @param bookerId    the member signed in, who would book.
     * @param facilityId  facility to book.
     * @param kind        an individual booking or a group one.
     * @param slots       its slots, each a stretch of whole hours, in any order.
     * @param attendeeIds everyone attending, the booker included.
     * @throws BusinessException with every broken rule, or if the session is not the
     *                           booker.
     */
    void check(long bookerId, long facilityId, BookingKind kind, List<Stretch> slots,
            List<Long> attendeeIds) throws BusinessException;

    /**
     * Books some hours of a facility on a day, spending one use of each attendee,
     * whatever the number of hours.
     *
     * @param bookerId    the member signed in, who books.
     * @param facilityId  facility to book.
     * @param kind        an individual booking or a group one.
     * @param slots       its slots, each a stretch of whole hours, in any order.
     * @param attendeeIds everyone attending, the booker included.
     * @return the booking.
     * @throws BusinessException if a rule of the bookings is broken, or the session
     *                           is not the booker.
     */
    Booking book(long bookerId, long facilityId, BookingKind kind, List<Stretch> slots,
            List<Long> attendeeIds) throws BusinessException;

    /**
     * Lists the bookings a member attends, latest first.
     *
     * @param memberId the member signed in.
     * @return the bookings, cancelled ones included.
     * @throws BusinessException if the session is not that member.
     */
    List<Booking> myBookings(long memberId) throws BusinessException;

    /**
     * Returns a page of the bookings a member attends, filtered by kind and state
     * and sorted by their date, when they were made or when they last changed.
     *
     * @param memberId the member signed in.
     * @param criteria filter and sort of the bookings.
     * @param page     page number, starting at 0.
     * @param size     bookings per page.
     * @return the page, with the total of bookings that match.
     * @throws BusinessException if the session is not that member.
     */
    Page<BookingSummary> pageOfMyBookings(long memberId, BookingCriteria criteria, int page, int size)
            throws BusinessException;

    /**
     * Tells on which page of the bookings of a member a booking falls, with the
     * filter and the sort of a criteria.
     *
     * @param memberId  the member signed in.
     * @param criteria  filter and sort of the bookings.
     * @param bookingId the booking to find.
     * @param size      bookings per page.
     * @return the page, from 0, or empty when the member does not attend the booking
     *         or the filter leaves it out.
     * @throws BusinessException if the session is not that member.
     */
    Optional<Integer> pageOfMyBooking(long memberId, BookingCriteria criteria, long bookingId, int size)
            throws BusinessException;

    /**
     * Why something cannot be booked: the rule it breaks and, when the rule is about
     * another attendee of the group, who.
     *
     * @param code     the code of the rule.
     * @param attendee the other attendee it is about; empty when it is about the
     *                 facility or the member who books.
     */
    record Reason(String code, Optional<Long> attendee) {

        /** Checks that the reason names a rule. */
        public Reason {
            assert code != null && !code.isBlank() : "the rule cannot be missing";
            assert attendee != null : "the attendee is empty, not null, when it is about no one else";
        }

        /**
         * A reason about the facility, the time or the member who books.
         *
         * @param code the code of the rule.
         */
        public Reason(String code) {
            this(code, Optional.empty());
        }
    }

    /**
     * An hour of the day of a facility, as a booking would take it: who is there
     * already and the rules a booking of it breaks, as its first slot and after it.
     * The gap of 24 hours is measured from the first slot, so an hour may be refused
     * as the first one and still be taken after it.
     *
     * @param start        when the hour starts, on the hour.
     * @param end          when it ends.
     * @param placesTaken  how many individual bookings share the hour.
     * @param heldByAGroup whether a group booking has the facility then.
     * @param yours        whether the member attends a booking of the facility then.
     * @param asFirst      the rules the hour breaks as the first slot of the booking,
     *                     empty when it can be.
     * @param afterFirst   the rules it breaks as a later slot, empty when it can be.
     */
    record HourSlot(LocalDateTime start, LocalDateTime end, long placesTaken, boolean heldByAGroup, boolean yours,
            List<Reason> asFirst, List<Reason> afterFirst) {

        /** Copies the reasons and checks the hour. */
        public HourSlot {
            assert start != null && end != null && start.isBefore(end) : "the hour has to make sense";
            assert placesTaken >= 0 : "no hour holds less than nobody";
            asFirst = List.copyOf(asFirst);
            afterFirst = List.copyOf(afterFirst);
        }

        /** @return whether a booking can start with this hour. */
        public boolean isFree() {
            return asFirst.isEmpty();
        }

        /** @return whether the hour can be taken only after the first slot of a booking. */
        public boolean onlyAfterTheFirst() {
            return !asFirst.isEmpty() && afterFirst.isEmpty();
        }
    }

    /**
     * The day of a facility as a member sees it for a booking of a kind and its
     * attendees: each hour it opens, with who is there and why it cannot be booked,
     * and the reasons that forbid the whole day, such as an attendee without uses.
     *
     * @param facility   the facility.
     * @param opens      when it opens that day.
     * @param closes     when it closes.
     * @param hours      every hour from the opening to the closing, in order.
     * @param dayReasons the reasons that forbid the whole day.
     */
    record FacilityDay(Facility facility, LocalDateTime opens, LocalDateTime closes, List<HourSlot> hours,
            List<Reason> dayReasons) {

        /** Copies the hours and the reasons, and checks the window. */
        public FacilityDay {
            assert facility != null : "the facility cannot be missing";
            assert opens != null && closes != null && opens.isBefore(closes) : "the window has to make sense";
            hours = List.copyOf(hours);
            dayReasons = List.copyOf(dayReasons);
        }

        /** @return the day of the facility. */
        public LocalDate day() {
            return opens.toLocalDate();
        }

        /**
         * The hour that starts at a moment.
         *
         * @param start when the hour starts.
         * @return the hour, or empty when the facility has none starting then.
         */
        public Optional<HourSlot> hourAt(LocalDateTime start) {
            assert start != null : "the start cannot be null";
            return hours.stream().filter(hour -> hour.start().equals(start)).findFirst();
        }

        /**
         * How many places an hour has left for an individual booking.
         *
         * @param hour an hour of the day.
         * @return the places left, or empty when the facility does not limit them.
         */
        public Optional<Long> placesLeft(HourSlot hour) {
            assert hour != null : "the hour cannot be null";
            return facility.knownCapacity().map(capacity -> Math.max(0, capacity - hour.placesTaken()));
        }

        /**
         * Tells why some slots of this day cannot be booked together: the rules of
         * their schedule first, alone, then the whole day, then each hour of each slot,
         * the first hour as the start of the booking and the others after it.
         *
         * @param slots the slots, of this day, in any order.
         * @return the reasons, each once, empty when they can be booked.
         */
        public List<Reason> reasonsFor(List<Stretch> slots) {
            assert slots != null : "the slots cannot be null";
            assert slots.stream().allMatch(slot -> slot.start().toLocalDate().equals(day())) : "slots of another day";
            if (slots.isEmpty())
                return List.of(new Reason("booking.time.required"));
            List<String> schedule = BookingPolicy.SCHEDULE.codes(slots);
            if (!schedule.isEmpty())
                return schedule.stream().map(Reason::new).toList();
            if (!dayReasons.isEmpty())
                return dayReasons;
            List<LocalDateTime> hours = slots.stream().flatMap(slot -> BookingPolicy.hoursOf(slot).stream()).sorted()
                    .toList();
            // The schedule already holds, so every hour is one of the day.
            List<Reason> reasons = new ArrayList<>();
            for (int index = 0; index < hours.size(); index++) {
                HourSlot hour = hourAt(hours.get(index)).orElseThrow();
                reasons.addAll(index == 0 ? hour.asFirst() : hour.afterFirst());
            }
            return reasons.stream().distinct().toList();
        }

        /**
         * Tells whether some slots of this day can be booked together.
         *
         * @param slots the slots.
         * @return {@code true} if {@link #reasonsFor} finds nothing.
         */
        public boolean isBookable(List<Stretch> slots) {
            return reasonsFor(slots).isEmpty();
        }
    }

    /**
     * A member who can be listed as an attendee of a booking, shown as little as lets
     * another member recognise them: never their email or their NIF.
     *
     * @param memberId       id of the member, their number when they have no account.
     * @param username       their username, empty when they have no account.
     * @param shortName      their name and the initial of their surname.
     * @param usesLeft       uses left on all the passes of the member.
     * @param usesByFacility remaining available uses for each facility, zero when absent.
     */
    record BookableMember(long memberId, Optional<String> username, String shortName, int usesLeft,
            Map<Long, Integer> usesByFacility) {

        /** Validates the display fields and copies the facility balances. */
        public BookableMember {
            assert username != null && shortName != null : "the handle of the member cannot be null";
            usesByFacility = Map.copyOf(usesByFacility);
        }

        public int usesLeftAt(long facilityId) { return usesByFacility.getOrDefault(facilityId, 0); }

        /** @return how the member is listed to the others, such as {@code ana_lopez (Ana L.)}. */
        public String label() {
            return labelOf(memberId, username, shortName);
        }
    }

    /**
     * A booking of the member as their list shows it: where and when, its state when
     * it was read, who made it and who attends, each one with their name already
     * found, so the list needs nothing else to show it.
     *
     * @param id           id of the booking.
     * @param version      version of the booking, to change it.
     * @param facilityId   id of the facility.
     * @param facilityName name the facility is stored with.
     * @param kind         individual or group.
     * @param slots        its slots, the first one first.
     * @param state        active, done once it started, or cancelled.
     * @param booker       the member who made it.
     * @param attendees    everyone who attends, the booker included.
     * @param createdAt    when it was made.
     * @param updatedAt    when it last changed.
     * @param cannotChange why the member who reads it cannot cancel it or change who
     *                     attends, by the rules of changing a booking, the first
     *                     reason first; empty when they can.
     */
    record BookingSummary(long id, int version, long facilityId, String facilityName, BookingKind kind,
            List<Stretch> slots, State state, Attendee booker, List<Attendee> attendees,
            LocalDateTime createdAt, LocalDateTime updatedAt, List<String> cannotChange) {

        /** The state of a booking when it was read. */
        public enum State {
            /** Active and not started yet: it can still change. */
            ACTIVE,
            /** Active and started: it took place. */
            DONE,
            /** Cancelled. */
            CANCELLED
        }

        /** Copies the attendees and checks that nothing is missing. */
        public BookingSummary {
            assert facilityName != null && kind != null && !slots.isEmpty() : "the booking is whole";
            assert state != null && booker != null && createdAt != null && updatedAt != null : "the booking is whole";
            slots = List.copyOf(slots);
            attendees = List.copyOf(attendees);
            cannotChange = List.copyOf(cannotChange);
        }

        /** @return when the booking starts: when its first slot does. */
        public LocalDateTime start() {
            return slots.get(0).start();
        }

        /** @return the members who attend, the booker included. */
        public List<Long> attendeeIds() {
            return attendees.stream().map(Attendee::memberId).toList();
        }

        /** @return whether the booking still holds its time, done or not. */
        public boolean isActive() {
            return state != State.CANCELLED;
        }
    }

    /**
     * A member who made or attends a booking, as a list of bookings names them: as
     * little as lets another member recognise them.
     *
     * @param memberId  id of the member, their number when they have no account.
     * @param username  their username, empty when they have no account.
     * @param shortName their name and the initial of their surname.
     * @param erased    whether the personal data of the member were erased: they keep
     *                  no name.
     */
    record Attendee(long memberId, Optional<String> username, String shortName, boolean erased) {

        /** Checks that the member has a handle. */
        public Attendee {
            assert username != null && shortName != null : "the handle of the member cannot be null";
        }

        /** @return how the member is listed to the others, such as {@code ana_lopez (Ana L.)}. */
        public String label() {
            return labelOf(memberId, username, shortName);
        }
    }

    /**
     * How a member is listed to the others, the same in every language.
     *
     * @param memberId  id of the member.
     * @param username  their username, empty when they have no account.
     * @param shortName their name and the initial of their surname, empty when unknown.
     * @return the username or the member number, and the short name between brackets.
     */
    static String labelOf(long memberId, Optional<String> username, String shortName) {
        String handle = username.orElse("#" + memberId);
        return shortName.isBlank() ? handle : handle + " (" + shortName + ")";
    }
}
