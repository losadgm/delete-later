package ips103.app.presentation.swing.ticket.form;

import java.util.List;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Ticket;
import ips103.app.domain.validation.ValidationError;
import ips103.app.presentation.swing.CrashDialog;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.auth.session.Session;
import ips103.app.service.employee.EmployeeService;
import ips103.app.service.employee.EmployeeService.Colleague;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.exceptions.UnexpectedException;
import ips103.app.service.ticket.TicketService;

/**
 * Controller of the new ticket window: loads the choices, opens the ticket
 * with the service and shows the broken rules next to their fields.
 */
public final class NewTicketController {
    private final TicketService tickets;
    private final EmployeeService employees;
    private final NewTicketViewModel model;
    private final NewTicketView view;
    private final Session session;
    private List<Colleague> colleagues = List.of();

    /**
     * Creates the controller and wires the window to it.
     *
     * @param tickets   use cases of the tickets.
     * @param employees use cases of the employees, to choose who opens the ticket.
     * @param session   session of the application: its user opens the ticket.
     * @param model     state of the window.
     * @param view      window to control.
     */
    public NewTicketController(TicketService tickets, EmployeeService employees, Session session,
            NewTicketViewModel model, NewTicketView view) {
        assert tickets != null : "the service cannot be null";
        assert employees != null : "the service cannot be null";
        assert model != null : "model cannot be null";
        assert view != null : "view cannot be null";
        assert session != null : "the session cannot be null";

        this.tickets = tickets;
        this.employees = employees;
        this.session = session;
        this.model = model;
        this.view = view;
        view.setSubmitAction(this::submit);
        loadChoices();
    }

    /**
     * Opens the new ticket window, wired with its controller.
     *
     * @param chain chain of views the window belongs to.
     * @param root  composition root of the application.
     * @return the window that was opened.
     */
    public static NewTicketView open(ViewChain chain, CompositionRoot root) {
        assert chain != null : "the chain cannot be null";
        assert root != null : "the root cannot be null";

        NewTicketView view = prepare(chain, root);
        view.setVisible(true);
        return view;
    }

    /** Builds the window and wires it, without showing it: it is modal, so showing it blocks. */
    private static NewTicketView prepare(ViewChain chain, CompositionRoot root) {
        NewTicketView view = new NewTicketView(chain);
        new NewTicketController(root.tickets, root.employees, root.session, new NewTicketViewModel(), view);
        chain.attach(view, view::retranslate);
        return view;
    }

    private void loadChoices() {
        try {
            view.setFacilities(tickets.listFacilities());
            colleagues = employees.listColleagues();
            long author = sessionEmployeeId();
            view.setAuthor(author > 0 ? nameOf(author) : Messages.text("ticket.new.noSession"));
        } catch (BusinessException error) {
            view.showStatus(error.getMessage());
        } catch (UnexpectedException fatal) {
            view.dispose();
            CrashDialog.show(fatal);
        }
    }

    /** Opens the ticket with the data of the window. */
    void submit() {
        view.clearErrors();
        model.setFacilityId(view.facilityId());
        model.setType(view.type());
        model.setDescription(view.description());
        model.setAuthorId(sessionEmployeeId());

        if (model.getAuthorId() <= 0) {
            view.showStatus(Messages.text("ticket.new.noSession"));
            return;
        }

        Ticket ticket = model.toTicket();
        try {
            Ticket saved = tickets.openTicket(ticket);
            // The service returns the same object when it creates the ticket, and the
            // existing one when it merges the report into it.
            boolean created = saved == ticket;
            String id = String.valueOf(saved.getId());
            view.showOpened(openedMessage(saved, created, id));
            view.dispose();
        } catch (BusinessException error) {
            showBusinessError(error);
        } catch (UnexpectedException fatal) {
            view.dispose();
            CrashDialog.show(fatal);
        }
    }

    /** @return the employee of the user of the session, 0 if there is none. */
    private long sessionEmployeeId() {
        return session.employeeId().orElse(0L);
    }

    private String openedMessage(Ticket saved, boolean created, String id) {
        if (!created)
            return Messages.format("ticket.new.merged", id);
        if (saved.getAssigneeId() == null)
            return Messages.format("ticket.new.created", id);
        return Messages.format("ticket.new.assigned", id, nameOf(saved.getAssigneeId()));
    }

    private String nameOf(long employeeId) {
        return colleagues.stream().filter(colleague -> colleague.id() == employeeId).findFirst()
                .map(Colleague::fullName)
                .orElse("#" + employeeId);
    }

    private void showBusinessError(BusinessException error) {
        if (error.validation().isEmpty()) {
            view.showStatus(error.getMessage());
            return;
        }
        for (ValidationError rule : error.validation().get().errors())
            view.showError(rule.property(), Messages.text("validation." + rule.code()));
    }

    /**
     * Opens the new ticket window with a facility already chosen.
     *
     * @param chain      chain of views the window belongs to.
     * @param root       composition root of the application.
     * @param facilityId the facility the ticket is about.
     * @return the window that was opened.
     */
    public static java.util.Optional<NewTicketView> open(ViewChain chain, CompositionRoot root, long facilityId) {
        assert chain != null && root != null : "the chain and the root cannot be null";
        NewTicketView view = prepare(chain, root);
        // The facility is chosen before showing the window, which is modal and blocks until closed.
        view.selectFacility(facilityId);
        view.setVisible(true);
        return java.util.Optional.of(view);
    }

}
