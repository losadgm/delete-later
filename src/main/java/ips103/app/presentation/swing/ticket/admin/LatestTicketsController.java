package ips103.app.presentation.swing.ticket.admin;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Ticket;
import ips103.app.domain.value.TicketStatus;
import ips103.app.presentation.swing.CrashDialog;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.swing.ticket.detail.TicketDetailController;
import ips103.app.presentation.swing.ticket.detail.TicketDetailPanel;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.exceptions.UnexpectedException;

/**
 * Controller of the window of the latest tickets of the administrator: loads
 * the most recently created tickets that are not closed, 10 at a time, shows
 * their detail on the right side of the same window, reassigns them and
 * changes their status.
 */
public final class LatestTicketsController {
    /** How many more tickets each load shows. */
    private static final int PAGE_SIZE = 10;

    private final CompositionRoot root;
    private final LatestTicketsViewModel model;
    private final LatestTicketsView view;
    private int shown = PAGE_SIZE;

    /**
     * Creates the controller and wires the window to it.
     *
     * @param chain chain of views the window belongs to.
     * @param root  composition root of the application: the use cases, the
     *              session and the clock.
     * @param model state of the window.
     * @param view  window to control.
     */
    public LatestTicketsController(ViewChain chain, CompositionRoot root, LatestTicketsViewModel model,
            LatestTicketsView view) {
        assert chain != null : "the chain cannot be null";
        assert root != null : "the root cannot be null";
        assert model != null : "model cannot be null";
        assert view != null : "view cannot be null";

        this.root = root;
        this.model = model;
        this.view = view;
        view.setRefreshAction(this::reload);
        view.setMoreAction(this::showMore);
        view.setOpenAction(this::openTicket);
        view.setSelectionAction(this::followSelection);
        view.setStatusAction(this::changeStatus);
        view.setReassignAction(this::reassign);
        reload();
    }

    /**
     * Opens the window of the latest tickets, wired with its controller.
     *
     * @param chain chain of views the window belongs to.
     * @param root  composition root of the application.
     * @return the window that was opened.
     */
    public static LatestTicketsView open(ViewChain chain, CompositionRoot root) {
        assert chain != null : "the chain cannot be null";
        assert root != null : "the root cannot be null";

        LatestTicketsViewModel model = new LatestTicketsViewModel();
        LatestTicketsView view = new LatestTicketsView(chain, model);
        new LatestTicketsController(chain, root, model, view);
        chain.attach(view, view::retranslate);
        view.openMaximized();
        return view;
    }

    /**
     * Loads the latest tickets and the names needed to show them. It asks for
     * one ticket more than it shows: if it comes, there are more to load.
     */
    void reload() {
        LocalDateTime now = LocalDateTime.now(root.clock);
        try {
            Map<Long, String> facilities = new HashMap<>();
            root.tickets.listFacilities().forEach(facility -> facilities.put(facility.getId(), facility.getName()));
            Map<Long, String> people = new HashMap<>();
            root.employees.listColleagues()
                    .forEach(employee -> people.put(employee.id(), employee.fullName()));
            List<Ticket> found = root.tickets.listLatestTickets(shown + 1);
            boolean hasMore = found.size() > shown;
            List<Ticket> tickets = hasMore ? found.subList(0, shown) : found;
            model.setResult(tickets, hasMore, facilities, people, Optional.empty(), now);
        } catch (BusinessException error) {
            model.setResult(List.of(), false, Map.of(), Map.of(), Optional.of(error.getMessage()), now);
        } catch (UnexpectedException fatal) {
            CrashDialog.show(fatal);
        }
    }

    /** Shows 10 tickets more. */
    private void showMore() {
        shown += PAGE_SIZE;
        reload();
    }

    /**
     * Shows the detail of the ticket, with its conversation and its history, on
     * the right side of the window.
     */
    private void openTicket(Ticket ticket) {
        TicketDetailPanel detail = TicketDetailController.embedForAdmin(root, ticket, this::reload,
                view::hideDetail);
        view.showDetail(detail);
    }

    /**
     * While the detail is shown, choosing another ticket in the table shows the
     * detail of that one. It also refreshes the detail after the list is loaded
     * again.
     */
    private void followSelection(Ticket ticket) {
        if (view.isDetailShown())
            openTicket(ticket);
    }

    /** Asks for the new status, changes it and loads the list again. */
    private void changeStatus(Ticket ticket) {
        long adminId = adminId();
        if (adminId <= 0)
            return;
        Optional<TicketStatus> chosen = view.chooseStatus(ticket);
        if (chosen.isPresent())
            apply(() -> root.tickets.changeTicketStatus(ticket.getId(), chosen.get(), adminId));
    }

    /** Asks who takes the ticket, reassigns it and loads the list again. */
    private void reassign(Ticket ticket) {
        long adminId = adminId();
        if (adminId <= 0)
            return;
        Optional<Long> chosen = view.chooseAssignee(ticket);
        if (chosen.isPresent())
            apply(() -> root.tickets.reassignTicket(ticket.getId(), chosen.get(), adminId));
    }

    /**
     * @return the employee of the administrator of the session, 0 (after showing
     *         an error) if there is none.
     */
    private long adminId() {
        long adminId = root.session.employeeId().orElse(0L);
        if (adminId <= 0)
            view.showError(Messages.text("ticket.new.noSession"));
        return adminId;
    }

    /**
     * Runs a change of a ticket and loads the list again; a broken business rule
     * is shown to the administrator.
     */
    private void apply(Change change) {
        try {
            change.apply();
        } catch (BusinessException error) {
            view.showError(error.getMessage());
        } catch (UnexpectedException fatal) {
            CrashDialog.show(fatal);
            return;
        }
        reload();
    }

    /** A change of a ticket that can break a business rule. */
    @FunctionalInterface
    private interface Change {
        void apply() throws BusinessException;
    }
}