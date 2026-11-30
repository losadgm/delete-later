package ips103.app.presentation.swing.booking;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

import ips103.app.presentation.utils.i18n.FacilityNames;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.validation.booking.Stretch;
import ips103.app.domain.value.BookingCriteria;
import ips103.app.domain.value.Page;
import ips103.app.presentation.swing.core.ObservableViewModel;
import ips103.app.service.booking.BookingService.Attendee;
import ips103.app.service.booking.BookingService.BookableMember;
import ips103.app.service.booking.BookingService.BookingSummary;
import ips103.app.service.booking.BookingService.FacilityDay;
import ips103.app.service.booking.BookingService.Reason;

/**
 * State of the bookings window of a member: what can be booked, who can attend,
 * when the chosen facility is taken, and the member's own bookings.
 */
public final class BookingViewModel extends ObservableViewModel {
    private final long memberId;
    private List<Facility> facilities = List.of();
    /** The other members by the label the window shows, in order. */
    private Map<String, Long> others = new LinkedHashMap<>();
    private Map<Long, String> names = Map.of();
    /** How each member is listed: the name and the account that tells namesakes apart. */
    private Map<Long, String> labels = Map.of();
    /** Uses left on the passes of each member, by id. */
    private Map<Long, Integer> uses = Map.of();
    private Map<Long, Map<Long, Integer>> facilityUses = Map.of();
    /** The page of the bookings of the member on show. */
    private Page<BookingSummary> bookings = new Page<>(List.of(), 0, 1, 0);
    /** How the bookings of the member are filtered and sorted. */
    private BookingCriteria criteria = new BookingCriteria();
    private final int pageSize;
    private List<FacilityDay> availability = List.of();
    /** The day of the form, when the timeline is showing another one. */
    private List<FacilityDay> formAvailability = List.of();
    private int usesLeft;

    /**
     * Creates the state of the window of a member.
     *
     * @param memberId the member the window was opened for.
     * @param pageSize bookings per page of the list of the member.
     */
    public BookingViewModel(long memberId, int pageSize) {
        assert memberId > 0 : "the window belongs to a member: " + memberId;
        assert pageSize > 0 : "a page holds at least one booking";
        this.memberId = memberId;
        this.pageSize = pageSize;
    }

    /**
     * Replaces what the window shows and notifies the listeners.
     *
     * @param facilities the facilities that can be booked.
     * @param members    every member who can attend.
     * @param usesLeft   the uses the member has left.
     */
    public void setData(List<Facility> facilities, List<BookableMember> members, int usesLeft) {
        assert facilities != null && members != null : "the data cannot be null";
        this.facilities = List.copyOf(facilities);
        this.usesLeft = usesLeft;
        Map<Long, String> byId = new LinkedHashMap<>();
        Map<Long, String> labelOf = new LinkedHashMap<>();
        Map<Long, Integer> usesOf = new LinkedHashMap<>();
        Map<Long, Map<Long, Integer>> scopedUses = new LinkedHashMap<>();
        Map<String, Long> byLabel = new LinkedHashMap<>();
        for (BookableMember member : members) {
            byId.put(member.memberId(), member.label());
            labelOf.put(member.memberId(), member.label());
            usesOf.put(member.memberId(), member.usesLeft());
            scopedUses.put(member.memberId(), member.usesByFacility());
            if (member.memberId() != memberId)
                byLabel.put(member.label(), member.memberId());
        }
        this.names = byId;
        this.labels = labelOf;
        this.uses = usesOf;
        this.facilityUses = Map.copyOf(scopedUses);
        this.others = byLabel;
        notifyListeners();
    }

    /**
     * Replaces the hours of the chosen day and notifies the listeners.
     *
     * @param availability every facility with its day.
     */
    public void setAvailability(List<FacilityDay> availability) {
        assert availability != null : "the availability cannot be null";
        this.availability = List.copyOf(availability);
        notifyListeners();
    }

    /**
     * Replaces the day of the form when the timeline is looking at another one, so
     * what the form holds can still be checked. Empty when both show the same day.
     *
     * @param formAvailability every facility with its day, on the day of the form.
     */
    public void setFormAvailability(List<FacilityDay> formAvailability) {
        assert formAvailability != null : "the availability cannot be null";
        this.formAvailability = List.copyOf(formAvailability);
        notifyListeners();
    }

    /**
     * The day of a facility, as far as the days loaded tell: the one the timeline
     * shows or, when the form is on another day, the day of the form.
     *
     * @param facilityId the facility.
     * @param day        the day.
     * @return the day of the facility, empty when it is not loaded.
     */
    public Optional<FacilityDay> dayOf(long facilityId, LocalDate day) {
        assert day != null : "the day cannot be null";
        return Stream.concat(availability.stream(), formAvailability.stream())
                .filter(loaded -> loaded.facility().getId() == facilityId && loaded.day().equals(day)).findFirst();
    }

    /**
     * Tells why the slots of the form cannot be booked, as far as the days loaded
     * tell: what the facility, the member and the other attendees chosen allow, by
     * the same rules that book.
     *
     * @param facilityId the facility of the form.
     * @param slots      the slots of the form.
     * @return the reasons, the rules of the schedule first; empty when they can be
     *         booked or when their day is not loaded.
     */
    public List<Reason> problemsWith(long facilityId, List<Stretch> slots) {
        assert slots != null : "the slots cannot be null";
        if (slots.isEmpty())
            return List.of();
        return dayOf(facilityId, slots.get(0).start().toLocalDate()).map(day -> day.reasonsFor(slots))
                .orElse(List.of());
    }

    /** @return the member the window was opened for. */
    public long memberId() {
        return memberId;
    }

    /** @return the facilities that can be booked. */
    public List<Facility> facilities() {
        return facilities;
    }

    /** @return the labels of the other members, to choose who attends. */
    public List<String> otherMembers() {
        return List.copyOf(others.keySet());
    }

    /**
     * Turns the chosen labels into the attendees of a booking: the member of the
     * window first, then the others in the order they were chosen.
     *
     * @param labels the labels of the other members chosen.
     * @return the ids of everyone who attends.
     */
    public List<Long> attendees(List<String> labels) {
        assert labels != null : "the labels cannot be null";
        List<Long> ids = new ArrayList<>();
        ids.add(memberId);
        labels.stream().map(others::get).filter(Objects::nonNull).forEach(ids::add);
        return ids;
    }

    /**
     * Returns the labels of the other attendees of a booking, as the window lists
     * them.
     *
     * @param booking a booking of the member.
     * @return the labels of its attendees but the member of the window.
     */
    public List<String> otherLabels(BookingSummary booking) {
        assert booking != null : "the booking cannot be null";
        return booking.attendees().stream().filter(attendee -> attendee.memberId() != memberId)
                .map(Attendee::label).toList();
    }

    /**
     * Returns the name of a member.
     *
     * @param id id of the member.
     * @return the name, or the id when the member is unknown.
     */
    public String nameOf(long id) {
        return names.getOrDefault(id, "#" + id);
    }

    /**
     * Returns the name of a facility.
     *
     * @param id id of the facility.
     * @return the name, or the id when the facility is unknown.
     */
    public String facilityName(long id) {
        return facilities.stream().filter(facility -> facility.getId() == id).map(Facility::getName)
                .map(FacilityNames::of).findFirst().orElse("#" + id);
    }

    /**
     * Returns whether a booking is done: active, and started by now.
     *
     * @param booking a booking the member attends.
     * @return {@code true} if it took place.
     */
    public boolean isDone(BookingSummary booking) {
        return booking.state() == BookingSummary.State.DONE;
    }

    /**
     * Returns whether the member of the window may still change a booking, as the
     * service found by the rules of changing a booking.
     *
     * @param booking a booking the member attends.
     * @return {@code true} if they can cancel it or change who attends.
     */
    public boolean canChange(BookingSummary booking) {
        return whyItCannotChange(booking).isEmpty();
    }

    /**
     * Tells why the member of the window cannot cancel a booking or change who
     * attends: the first reason the rules of changing a booking gave the service. The
     * window decides nothing of it.
     *
     * @param booking a booking the member attends.
     * @return the code of the rule that stops it, empty when they can change it.
     */
    public Optional<String> whyItCannotChange(BookingSummary booking) {
        return booking.cannotChange().stream().findFirst();
    }

    /** @return the bookings of the page on show, in the order of the criteria. */
    public List<BookingSummary> bookings() {
        return bookings.getContent();
    }

    /**
     * Replaces the page of the bookings on show and notifies the listeners.
     *
     * @param page the page, with the total of bookings that match the criteria.
     */
    public void setBookings(Page<BookingSummary> page) {
        assert page != null : "the page cannot be null";
        this.bookings = page;
        notifyListeners();
    }

    /** @return how the bookings of the member are filtered and sorted. */
    public BookingCriteria criteria() {
        return criteria;
    }

    /**
     * Replaces how the bookings are filtered and sorted. The page to show is asked for
     * again by whoever changed it.
     *
     * @param criteria the filter and the sort.
     */
    public void setCriteria(BookingCriteria criteria) {
        assert criteria != null : "the criteria cannot be null";
        this.criteria = criteria;
    }

    /** @return whether the bookings are filtered, so an empty list says so. */
    public boolean isFiltered() {
        return criteria.getKind().isPresent() || criteria.getState() != BookingCriteria.State.ANY;
    }

    /** @return bookings per page. */
    public int pageSize() {
        return pageSize;
    }

    /** @return the page on show, from 0. */
    public int pageNumber() {
        return bookings.getNumber();
    }

    /** @return how many pages there are. */
    public int totalPages() {
        return bookings.totalPages();
    }

    /** @return how many bookings match the criteria. */
    public long totalElements() {
        return bookings.getTotalElements();
    }

    /** @return the position of the first booking on show, from 1; 0 without any. */
    public int firstResult() {
        return bookings.getContent().isEmpty() ? 0 : bookings.getNumber() * bookings.getSize() + 1;
    }

    /** @return the position of the last booking on show. */
    public int lastResult() {
        return bookings.getNumber() * bookings.getSize() + bookings.getContent().size();
    }

    /** @return every facility with its hours on the chosen day. */
    public List<FacilityDay> availability() {
        return availability;
    }

    /** @return the uses the member has left. */
    public int usesLeft() {
        return usesLeft;
    }

    /** The signed-in member's balance for one facility; no other uses contribute. */
    public int usesLeft(long facilityId) { return usesOf(memberId, facilityId).orElse(0); }

    public String balanceText(Optional<Long> facilityId) {
        return facilityId.map(id -> Messages.format("booking.balance.facility",
                facilityName(id), usesLeft(id))).orElseGet(() ->
                Messages.format("booking.balance.all", usesLeft));
    }

    /**
     * Finds a booking of the member.
     *
     * @param id id of the booking.
     * @return the booking, or {@code Optional.empty()} if it is not in the list.
     */
    public Optional<BookingSummary> booking(long id) {
        return bookings.getContent().stream().filter(booking -> booking.id() == id).findFirst();
    }

    /**
     * Tells whether a list of attendees is the one a booking already has, in any
     * order: then there is nothing to save.
     *
     * @param booking   the booking.
     * @param attendees everyone who would attend, the member included.
     * @return {@code true} if nobody joins and nobody leaves.
     */
    public static boolean sameAttendees(BookingSummary booking, List<Long> attendees) {
        assert booking != null && attendees != null : "the booking and the attendees cannot be null";
        return new java.util.HashSet<>(attendees).equals(new java.util.HashSet<>(booking.attendeeIds()));
    }

    /**
     * Returns the uses left on the passes of a member.
     *
     * @param id id of the member.
     * @return the uses, or empty when the member is not listed.
     */
    public Optional<Integer> usesOf(long id) {
        return Optional.ofNullable(uses.get(id));
    }

    public Optional<Integer> usesOf(long id, long facilityId) {
        return Optional.ofNullable(facilityUses.get(id)).map(balances -> balances.getOrDefault(facilityId, 0));
    }

    /**
     * Returns the uses left of a member the window lists by a label.
     *
     * @param label how the window lists the member.
     * @return the uses, or empty when no member has that label.
     */
    public Optional<Integer> usesOfLabel(String label) {
        return Optional.ofNullable(others.get(label)).flatMap(this::usesOf);
    }

    public Optional<Integer> usesOfLabel(String label, long facilityId) {
        return Optional.ofNullable(others.get(label)).flatMap(id -> usesOf(id, facilityId));
    }

    /** Keeps stable attendee labels separate from their facility-dependent display balances. */
    public String attendeeBalanceText(String label, Optional<Long> facilityId) {
        return facilityId.map(id -> Messages.format("booking.attendee.balance",
                label, usesOfLabel(label, id).orElse(0))).orElseGet(() ->
                Messages.format("booking.attendee.balanceAll", label, usesOfLabel(label).orElse(0)));
    }

    /**
     * Names a member as the window lists them, so two members with the same name
     * can be told apart.
     *
     * @param id id of the member.
     * @return the name with its account, or the id when the member is unknown.
     */
    public String labelOf(long id) {
        return labels.getOrDefault(id, nameOf(id));
    }
}
