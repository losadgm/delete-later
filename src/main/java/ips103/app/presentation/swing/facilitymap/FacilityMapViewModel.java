package ips103.app.presentation.swing.facilitymap;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import ips103.app.presentation.swing.core.ObservableViewModel;
import ips103.app.presentation.swing.facilitymap.layout.ClubMap;
import ips103.app.presentation.swing.facilitymap.layout.MapFacility;
import ips103.app.service.facilitymap.FacilityMapService.FacilityTicket;
import ips103.app.service.facilitymap.FacilityMapService.FacilityStaffing;
import ips103.app.service.facilitymap.FacilityMapService.FacilityStatus;

/**
 * State of the club map window: the map, the last reading of the facilities with
 * the layers the session may see, the filters and the facility chosen.
 */
public final class FacilityMapViewModel extends ObservableViewModel {

    private final ClubMap map;
    private final boolean showsTickets;
    private final boolean showsStaff;
    private final Set<FacilityAction> actions;

    private List<FacilityStatus> statuses = List.of();
    private Map<Long, List<FacilityTicket>> tickets = Map.of();
    private Map<Long, FacilityStaffing> staffing = Map.of();
    private Optional<LocalDateTime> readAt = Optional.empty();
    /** The tickets of the reading before, to tell which tickets are new. */
    private Set<Long> knownTickets = Set.of();
    private Set<String> fresh = Set.of();
    /** How many readings there have been, so a pulse starts once per reading. */
    private int reading;

    private FacilityMapCriteria criteria = FacilityMapCriteria.ANY;
    private Optional<String> chosen = Optional.empty();
    /** The tickets of the facility chosen that the employee signed in takes part in. */
    private Map<Long, Set<TicketInvolvement>> involvement = Map.of();

    /**
     * Creates the state of a window.
     *
     * @param map            the club map it shows.
     * @param showsTickets whether the session may see the tickets.
     * @param showsStaff     whether the session may see the staff allocation.
     * @param actions        what the session may do from the details of a facility.
     */
    public FacilityMapViewModel(ClubMap map, boolean showsTickets, boolean showsStaff, Set<FacilityAction> actions) {
        assert map != null && actions != null : "the map and the actions cannot be null";
        this.map = map;
        this.showsTickets = showsTickets;
        this.showsStaff = showsStaff;
        this.actions = Set.copyOf(actions);
    }

    /**
     * Returns whether the details of a facility offer an action: the session may do
     * it, and it makes sense for the facility. A facility without a team cannot be
     * booked, and only one without a team needs one created.
     *
     * @param action the action.
     * @param status how the facility is doing.
     * @return whether the details offer it.
     */
    public boolean offers(FacilityAction action, FacilityStatus status) {
        if (!actions.contains(action))
            return false;
        return switch (action) {
            case BOOK -> status.staffed();
            case CREATE_TEAM -> !status.staffed();
            case NEW_TICKET, SEE_TICKETS -> true;
        };
    }

    /**
     * Keeps a new reading of the facilities. The tickets that were not in the
     * reading before are new, unless it is the first one.
     *
     * @param statuses  how each facility is doing.
     * @param tickets the unresolved tickets, empty when the layer is not shown.
     * @param staffing  the staff of each facility, empty when the layer is not shown.
     * @param at        when the reading was taken, by the clock of the club.
     */
    public void setReading(List<FacilityStatus> statuses, List<FacilityTicket> tickets,
            List<FacilityStaffing> staffing, LocalDateTime at) {
        assert statuses != null && tickets != null && staffing != null && at != null : "the reading is whole";
        boolean first = readAt.isEmpty();
        this.statuses = List.copyOf(statuses);
        this.tickets = tickets.stream().collect(Collectors.groupingBy(FacilityTicket::facilityId,
                LinkedHashMap::new, Collectors.toUnmodifiableList()));
        this.staffing = staffing.stream().collect(Collectors.toMap(FacilityStaffing::facilityId, s -> s,
                (one, other) -> one, LinkedHashMap::new));
        Set<Long> read = tickets.stream().map(FacilityTicket::ticketId).collect(Collectors.toSet());
        this.fresh = first ? Set.of() : tickets.stream()
                .filter(ticket -> !knownTickets.contains(ticket.ticketId()))
                .map(ticket -> codeOf(ticket.facilityId())).flatMap(Optional::stream)
                .collect(Collectors.toUnmodifiableSet());
        this.knownTickets = read;
        this.readAt = Optional.of(at);
        this.reading++;
        notifyListeners();
    }

    /**
     * Changes the filters.
     *
     * @param criteria the filters chosen.
     */
    public void setCriteria(FacilityMapCriteria criteria) {
        assert criteria != null : "the criteria cannot be null";
        this.criteria = criteria;
        notifyListeners();
    }

    /**
     * Chooses a facility, to show its details.
     *
     * @param code the code of the facility, or empty to choose none.
     */
    public void choose(Optional<String> code) {
        assert code != null : "the code cannot be null";
        this.chosen = code;
        this.involvement = Map.of();
        notifyListeners();
    }

    /**
     * Keeps how the employee signed in takes part in the tickets of the facility
     * chosen: the ones they opened or that are assigned to them, which they can open.
     *
     * @param involvement how they take part in each ticket, by its id.
     */
    public void setInvolvement(Map<Long, Set<TicketInvolvement>> involvement) {
        assert involvement != null : "the involvement cannot be null";
        this.involvement = Map.copyOf(involvement);
        notifyListeners();
    }

    /** @return the club map. */
    public ClubMap map() {
        return map;
    }

    /** @return whether the session may see the tickets. */
    public boolean showsTickets() {
        return showsTickets;
    }

    /** @return whether the session may see the staff allocation. */
    public boolean showsStaff() {
        return showsStaff;
    }

    /** @return how each facility is doing, in the last reading. */
    public List<FacilityStatus> statuses() {
        return statuses;
    }

    /**
     * Returns how a facility is doing.
     *
     * @param code the code of the facility.
     * @return its status, or empty when the last reading has none with that code.
     */
    public Optional<FacilityStatus> status(String code) {
        return statuses.stream().filter(status -> status.code().equals(code)).findFirst();
    }

    /**
     * Returns the unresolved tickets of a facility.
     *
     * @param facilityId the facility.
     * @return its tickets, oldest first; empty when it has none or they are not shown.
     */
    public List<FacilityTicket> ticketsOf(long facilityId) {
        return tickets.getOrDefault(facilityId, List.of());
    }

    /**
     * Returns the staff of a facility.
     *
     * @param facilityId the facility.
     * @return its staff, or empty when the layer is not shown.
     */
    public Optional<FacilityStaffing> staffingOf(long facilityId) {
        return Optional.ofNullable(staffing.get(facilityId));
    }

    /** @return when the last reading was taken, empty before the first one. */
    public Optional<LocalDateTime> readAt() {
        return readAt;
    }

    /** @return the codes of the facilities that have new tickets in the last reading. */
    public Set<String> fresh() {
        return fresh;
    }

    /** @return how many readings there have been. */
    public int reading() {
        return reading;
    }

    /** @return the filters chosen. */
    public FacilityMapCriteria criteria() {
        return criteria;
    }

    /**
     * Returns whether a facility meets the filters.
     *
     * @param status how the facility is doing.
     * @return whether it stays lit.
     */
    public boolean matches(FacilityStatus status) {
        return criteria.matches(status);
    }

    /** @return the code of the facility chosen, if any. */
    public Optional<String> chosen() {
        return chosen;
    }

    /** @return how the facility chosen is doing, if one is chosen and was read. */
    public Optional<FacilityStatus> chosenStatus() {
        return chosen.flatMap(this::status);
    }

    /**
     * Returns whether the employee signed in may open a ticket of the facility
     * chosen.
     *
     * @param ticketId the ticket.
     * @return whether they take part in it.
     */
    public boolean canOpen(long ticketId) {
        return involvement.containsKey(ticketId);
    }

    /**
     * Returns how the employee signed in takes part in a ticket of the facility chosen.
     *
     * @param ticketId the ticket.
     * @return how they take part, empty when they do not.
     */
    public Set<TicketInvolvement> involvementIn(long ticketId) {
        return involvement.getOrDefault(ticketId, Set.of());
    }

    /** @return the facilities read that the map does not place, in the order read. */
    public List<FacilityStatus> offTheMap() {
        Set<String> placed = map.facilities().stream().map(MapFacility::code).collect(Collectors.toSet());
        return statuses.stream().filter(status -> !placed.contains(status.code())).toList();
    }

    /** @return the codes the map places that no facility read has, in the order of the map. */
    public List<String> unknownCodes() {
        Set<String> read = new HashSet<>();
        statuses.forEach(status -> read.add(status.code()));
        return map.facilities().stream().map(MapFacility::code).filter(code -> !read.contains(code)).toList();
    }

    private Optional<String> codeOf(long facilityId) {
        return statuses.stream().filter(status -> status.facilityId() == facilityId).map(FacilityStatus::code)
                .findFirst();
    }
}
