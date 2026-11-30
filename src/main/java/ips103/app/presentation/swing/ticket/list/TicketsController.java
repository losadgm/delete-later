package ips103.app.presentation.swing.ticket.list;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Ticket;
import ips103.app.presentation.swing.CrashDialog;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.swing.ticket.detail.TicketDetailController;
import ips103.app.presentation.swing.ticket.form.NewTicketController;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.exceptions.UnexpectedException;

/**
 * Controller of the tickets window: loads the tickets the employee of the
 * session opened and the ones assigned to them, and opens the window of a new
 * ticket and the detail of a ticket. Every time one of them changes something,
 * the list is loaded again.
 */
public final class TicketsController {
    private final ViewChain chain;
    private final CompositionRoot root;
    private final TicketsViewModel model;
    private final TicketsView view;

    /**
     * Creates the controller and wires the window to it.
     *
     * @param chain chain of views the window belongs to.
     * @param root  composition root of the application: the use cases, the
     *              session and the clock.
     * @param model state of the window.
     * @param view  window to control.
     */
    public TicketsController(ViewChain chain, CompositionRoot root, TicketsViewModel model, TicketsView view) {
        assert chain != null : "the chain cannot be null";
        assert root != null : "the root cannot be null";
        assert model != null : "model cannot be null";
        assert view != null : "view cannot be null";

        this.chain = chain;
        this.root = root;
        this.model = model;
        this.view = view;
        view.setNewTicketAction(this::newTicket);
        view.setRefreshAction(this::reload);
        view.setOpenAction(this::openTicket);
        reload();
    }

    /**
     * Opens the tickets window, wired with its controller.
     *
     * @param chain chain of views the window belongs to.
     * @param root  composition root of the application.
     * @return the window that was opened.
     */
    public static TicketsView open(ViewChain chain, CompositionRoot root) {
        assert chain != null : "the chain cannot be null";
        assert root != null : "the root cannot be null";

        TicketsViewModel model = new TicketsViewModel();
        TicketsView view = new TicketsView(chain, model);
        new TicketsController(chain, root, model, view);
        chain.attach(view, view::retranslate);
        view.openMaximized();
        return view;
    }

    /** Opens the window of a new ticket; the list is loaded again when it closes. */
    private void newTicket() {
        if (sessionEmployeeId() <= 0) {
            view.showError(Messages.text("ticket.new.noSession"));
            return;
        }
        // The window is modal: it returns when it is closed, saved or not.
        NewTicketController.open(chain, root);
        reload();
    }

    /** Opens the detail of a ticket; the list is loaded again when it changes. */
    private void openTicket(Ticket ticket) {
        assert ticket != null : "ticket cannot be null";
        TicketDetailController.open(chain, root, ticket, model.isMine(ticket), this::reload);
    }

    /** Loads both lists of the employee of the session. */
    void reload() {
        long employeeId = sessionEmployeeId();
        LocalDateTime now = LocalDateTime.now(root.clock);
        if (employeeId <= 0) {
            model.setResult(0, List.of(), List.of(), Map.of(), Map.of(),
                    Optional.of(Messages.text("ticket.new.noSession")), now);
            return;
        }
        try {
            Map<Long, String> facilities = new HashMap<>();
            root.tickets.listFacilities().forEach(facility -> facilities.put(facility.getId(), facility.getName()));
            Map<Long, String> people = new HashMap<>();
            root.employees.listColleagues()
                    .forEach(employee -> people.put(employee.id(), employee.fullName()));
            List<Ticket> created = root.tickets.listMyTickets(employeeId);
            List<Ticket> assigned = root.tickets.listAssignedTickets(employeeId);
            model.setResult(employeeId, created, assigned, facilities, people, Optional.empty(), now);
        } catch (BusinessException error) {
            model.setResult(employeeId, List.of(), List.of(), Map.of(), Map.of(), Optional.of(error.getMessage()),
                    now);
        } catch (UnexpectedException fatal) {
            CrashDialog.show(fatal);
        }
    }

    /** @return the employee of the user of the session, 0 if there is none. */
    private long sessionEmployeeId() {
        return root.session.employeeId().orElse(0L);    
    }

    /**
     * Opens the tickets window filtered by one facility.
     *
     * @param chain      chain of views the window belongs to.
     * @param root       composition root of the application.
     * @param facilityId the facility whose tickets are shown.
     * @return the window that was opened.
     */
    public static java.util.Optional<TicketsView> open(ViewChain chain, CompositionRoot root, long facilityId) {
        TicketsView view = open(chain, root);
        view.selectFacilityFilter(facilityId);
        return java.util.Optional.of(view);
    }

}
