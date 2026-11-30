package ips103.app.presentation.swing.facilitymap;

import java.awt.Component;
import java.awt.Window;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Ticket;
import ips103.app.domain.validation.booking.BookingPolicy;
import ips103.app.domain.validation.booking.Stretch;
import ips103.app.presentation.swing.CrashDialog;
import ips103.app.presentation.swing.booking.BookingController;
import javax.swing.JOptionPane;
import ips103.app.presentation.swing.core.AccessGate;
import ips103.app.presentation.swing.core.ErrorTexts;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.swing.facilitymap.layout.ClubMap;
import ips103.app.presentation.swing.facilitymap.layout.ClubMapException;
import ips103.app.presentation.swing.facilitymap.layout.ClubMapReader;
import ips103.app.presentation.swing.facilitymap.layout.MapSource;
import ips103.app.presentation.swing.ticket.detail.TicketDetailController;
import ips103.app.presentation.swing.ticket.form.NewTicketController;
import ips103.app.presentation.swing.ticket.list.TicketsController;
import ips103.app.presentation.swing.workteam.form.CreateWorkTeamController;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.exceptions.UnexpectedException;
import ips103.app.service.facilitymap.FacilityMapService.FacilityTicket;
import ips103.app.service.facilitymap.FacilityMapService.FacilityStaffing;
import ips103.app.service.facilitymap.FacilityMapService.FacilityStatus;

/**
 * Controller of the club map window: reads the layers the session may see, again
 * when the person asks, and opens the tickets the employee signed in takes part in.
 */
public final class FacilityMapController {

    /** The hour proposed on a day after today, as the bookings window proposes it. */
    private static final LocalTime PROPOSED_HOUR = LocalTime.of(10, 0);

    private final ViewChain chain;
    private final CompositionRoot root;
    private final FacilityMapViewModel model;
    private final FacilityMapView view;

    /**
     * Wires a window to the use cases and reads the map for the first time.
     *
     * @param chain chain of views the window belongs to.
     * @param root  composition root of the application.
     * @param model state of the window.
     * @param view  window to control.
     */
    public FacilityMapController(ViewChain chain, CompositionRoot root, FacilityMapViewModel model,
            FacilityMapView view) {
        assert chain != null && root != null && model != null && view != null : "the dependencies cannot be null";
        this.chain = chain;
        this.root = root;
        this.model = model;
        this.view = view;
        model.addListener(view::render);
        view.setCriteriaAction(model::setCriteria);
        view.setChooseAction(this::choose);
        view.setRefreshAction(this::refresh);
        view.setOpenTicketAction(this::openTicket);
        view.setFacilityAction(FacilityAction.BOOK, this::book);
        view.setFacilityAction(FacilityAction.NEW_TICKET,
                status -> readAgainWhenClosed(NewTicketController.open(chain, root, status.facilityId())));
        view.setFacilityAction(FacilityAction.SEE_TICKETS,
                status -> readAgainWhenClosed(TicketsController.open(chain, root, status.facilityId())));
        view.setFacilityAction(FacilityAction.CREATE_TEAM,
                status -> readAgainWhenClosed(CreateWorkTeamController.open(chain, root, status.facilityId())));
        refresh();
    }

    /**
     * Opens the club map with the layers the session may see. If it may not see the
     * map, or the map cannot be read, no window opens: the reason is shown instead.
     *
     * @param chain chain of views the window belongs to.
     * @param root  composition root of the application.
     * @return the window that was opened, or {@code Optional.empty()} if none could.
     */
    public static Optional<FacilityMapView> open(ViewChain chain, CompositionRoot root) {
        assert chain != null && root != null : "the chain and the root cannot be null";
        Optional<Component> parent = chain.current().map(Component.class::cast);
        if (parent.isPresent() && !AccessGate.allows(parent.get(), root, "window.title.facilityMap",
                Permission.VIEW_FACILITY_MAP))
            return Optional.empty();
        if (parent.isEmpty() && !root.authorization.has(Permission.VIEW_FACILITY_MAP))
            return Optional.empty();
        ClubMap map;
        try {
            map = ClubMapReader.read(MapSource.resolve());
        } catch (ClubMapException broken) {
            parent.ifPresent(window -> JOptionPane.showMessageDialog(window,
                    describe(broken)));
            return Optional.empty();
        }
        FacilityMapViewModel model = new FacilityMapViewModel(map,
                root.authorization.has(Permission.VIEW_FACILITY_TICKETS),
                root.authorization.has(Permission.VIEW_STAFF_ALLOCATION), actionsOf(root));
        FacilityMapView view = new FacilityMapView(chain, model);
        new FacilityMapController(chain, root, model, view);
        chain.attach(view, view::retranslate);
        view.openMaximized();
        return Optional.of(view);
    }

    /**
     * What the session may do from the details of a facility: book it as a member,
     * open or see its tickets as an employee, create its team as the administrator.
     *
     * @param root composition root of the application.
     * @return the actions the session may take.
     */
    static Set<FacilityAction> actionsOf(CompositionRoot root) {
        Set<FacilityAction> actions = EnumSet.noneOf(FacilityAction.class);
        if (root.authorization.has(Permission.BOOK_FACILITY) && root.session.memberId().isPresent())
            actions.add(FacilityAction.BOOK);
        if (root.session.employeeId().isPresent()) {
            if (root.authorization.has(Permission.OPEN_TICKET))
                actions.add(FacilityAction.NEW_TICKET);
            if (root.authorization.has(Permission.VIEW_OWN_TICKETS))
                actions.add(FacilityAction.SEE_TICKETS);
        }
        if (root.authorization.has(Permission.CREATE_WORK_TEAM))
            actions.add(FacilityAction.CREATE_TEAM);
        return actions;
    }

    /**
     * The first hour a member could book: the next one today when the club is open
     * then, or ten in the morning of the next day it opens.
     *
     * @param now the time of the club.
     * @return when the hour starts.
     */
    static LocalDateTime firstBookableHour(LocalDateTime now) {
        LocalDateTime next = BookingPolicy.firstStart(now);
        if (BookingPolicy.SLOT_TIME.holds(new Stretch(next, next.plus(BookingPolicy.HOUR))))
            return next;
        LocalDate day = now.toLocalDate().plusDays(1);
        while (!BookingPolicy.OPEN_DAYS.contains(day.getDayOfWeek()))
            day = day.plusDays(1);
        return day.atTime(PROPOSED_HOUR);
    }

    /**
     * What is wrong with a club map, in the language in use.
     *
     * @param broken why the map cannot be read.
     * @return the text for the person.
     */
    static String describe(ClubMapException broken) {
        String problem = Messages.format("map.error." + broken.problem().name(), broken.getMessage());
        return broken.line().map(line -> Messages.format("map.error.line", line, problem)).orElse(problem);
    }

    /**
     * Opens the bookings with the facility and the hour the map says can be booked
     * today, or the first hour of the next day the club opens.
     */
    private void book(FacilityStatus status) {
        LocalDateTime hour = status.bookableFrom().orElseGet(() -> firstBookableHour(LocalDateTime.now(root.clock)));
        readAgainWhenClosed(BookingController.open(chain, root, status.facilityId(), hour.toLocalDate(),
                hour.toLocalTime()));
    }

    /** Reads the map again when a window opened from it closes: what was done there shows here. */
    private void readAgainWhenClosed(Optional<? extends Window> opened) {
        opened.ifPresent(window -> window.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent event) {
                refresh();
            }
        }));
    }

    /** Reads every layer the session may see, by the clock of the club. */
    void refresh() {
        try {
            // A member sees whether they can book, by their own rules too, as their
            // timeline of bookings shows it; anyone else, by the rules of the club.
            Optional<Long> member = root.session.memberId().filter(id -> root.authorization.has(
                    Permission.BOOK_FACILITY));
            List<FacilityStatus> statuses = member.isPresent() ? root.facilityMap.statusesOf(member.get())
                    : root.facilityMap.statuses();
            List<FacilityTicket> tickets = model.showsTickets() ? root.facilityMap.tickets() : List.of();
            List<FacilityStaffing> staffing = model.showsStaff() ? root.facilityMap.staffing() : List.of();
            model.setReading(statuses, tickets, staffing, LocalDateTime.now(root.clock));
            model.chosen().ifPresent(code -> model.setInvolvement(involvement()));
        } catch (BusinessException error) {
            view.showError(ErrorTexts.of(error));
        } catch (UnexpectedException fatal) {
            CrashDialog.show(fatal);
        }
    }

    /**
     * Chooses a facility and finds which of its tickets the employee signed in
     * may open.
     *
     * @param code the code of the facility, or empty for none.
     */
    private void choose(Optional<String> code) {
        model.choose(code);
        if (code.isPresent())
            model.setInvolvement(involvement());
    }

    /**
     * How the employee signed in takes part in the tickets of the facility chosen:
     * those they opened or reported, and those assigned to them.
     */
    private Map<Long, Set<TicketInvolvement>> involvement() {
        Optional<Long> employee = root.session.employeeId();
        if (!model.showsTickets() || employee.isEmpty()
                || !root.authorization.has(Permission.VIEW_OWN_TICKETS))
            return Map.of();
        try {
            Map<Long, Set<TicketInvolvement>> involved = new HashMap<>();
            root.tickets.listMyTickets(employee.get()).forEach(ticket -> involved
                    .computeIfAbsent(ticket.getId(), id -> EnumSet.noneOf(TicketInvolvement.class))
                    .add(TicketInvolvement.OPENED));
            root.tickets.listAssignedTickets(employee.get()).forEach(ticket -> involved
                    .computeIfAbsent(ticket.getId(), id -> EnumSet.noneOf(TicketInvolvement.class))
                    .add(TicketInvolvement.ASSIGNED));
            Set<Long> here = model.chosenStatus().map(status -> model.ticketsOf(status.facilityId()).stream()
                    .map(FacilityTicket::ticketId).collect(Collectors.toSet())).orElse(Set.of());
            involved.keySet().retainAll(here);
            return involved;
        } catch (BusinessException error) {
            return Map.of();
        } catch (UnexpectedException fatal) {
            CrashDialog.show(fatal);
            return Map.of();
        }
    }

    /**
     * Opens the detail of a ticket the employee signed in takes part in, and reads
     * the map again when it changes there.
     *
     * @param ticketId the ticket of the ticket.
     */
    private void openTicket(long ticketId) {
        Optional<Long> employee = root.session.employeeId();
        if (employee.isEmpty())
            return;
        try {
            List<Ticket> mine = root.tickets.listMyTickets(employee.get());
            Optional<Ticket> reported = mine.stream().filter(ticket -> ticket.getId() == ticketId).findFirst();
            Optional<Ticket> ticket = reported.isPresent() ? reported
                    : root.tickets.listAssignedTickets(employee.get()).stream()
                            .filter(assigned -> assigned.getId() == ticketId).findFirst();
            ticket.ifPresent(found -> TicketDetailController.open(chain, root, found, reported.isPresent(), this::refresh));
        } catch (BusinessException error) {
            view.showError(ErrorTexts.of(error));
        } catch (UnexpectedException fatal) {
            CrashDialog.show(fatal);
        }
    }
}
