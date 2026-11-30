package ips103.app.presentation.swing.ticket.detail;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Ticket;
import ips103.app.domain.entity.TicketComment;
import ips103.app.domain.entity.TicketHistoryEntry;
import ips103.app.domain.value.TicketStatus;
import ips103.app.presentation.swing.CrashDialog;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.swing.ticket.TicketTexts;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.auth.session.Session;
import ips103.app.service.employee.EmployeeService;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.exceptions.UnexpectedException;
import ips103.app.service.ticket.TicketService;

/**
 * Controller of the detail of a ticket: loads its conversation and its
 * history, sends the replies of the author, and asks for details or closes the
 * ticket for the assignee. After every change it loads the ticket again and
 * tells the list, so both show the same. The administrator can open the
 * detail of any ticket, even if they have nothing to do with it.
 *
 * <p>
 * The detail is a {@link TicketDetailPanel}: it can be shown in its own window
 * ({@link #open}) or embedded in another window ({@link #embedForAdmin}).
 */
public final class TicketDetailController {
    private final TicketService tickets;
    private final EmployeeService employees;
    private final Session session;
    private final Clock clock;
    private final TicketDetailViewModel model;
    private final TicketDetailPanel view;
    private final Runnable onChange;
    private final boolean admin;

    /**
     * Creates the controller and wires the panel to it.
     *
     * @param tickets        use cases of the tickets.
     * @param employees      use cases of the employees, to show their names.
     * @param session        session of the application: its user is the viewer.
     * @param clock          clock that gives the date shown in the dialogs.
     * @param ticket         ticket to show.
     * @param viewerReported whether the viewer opened or reported the ticket.
     * @param admin          whether the administrator opened it from the latest
     *                       tickets, so its conversation and history are read as
     *                       administrator.
     * @param model          state of the detail.
     * @param view           panel to control.
     * @param onChange       action to run after the ticket changes (reload the
     *                       list).
     */
    public TicketDetailController(TicketService tickets, EmployeeService employees, Session session, Clock clock,
            Ticket ticket, boolean viewerReported, boolean admin, TicketDetailViewModel model,
            TicketDetailPanel view, Runnable onChange) {
        assert tickets != null : "the service cannot be null";
        assert employees != null : "the service cannot be null";
        assert session != null : "the session cannot be null";
        assert clock != null : "the clock cannot be null";
        assert ticket != null : "ticket cannot be null";
        assert model != null : "model cannot be null";
        assert view != null : "view cannot be null";
        assert onChange != null : "the action cannot be null";

        this.tickets = tickets;
        this.employees = employees;
        this.session = session;
        this.clock = clock;
        this.model = model;
        this.view = view;
        this.onChange = onChange;
        this.admin = admin;
        view.setSendAction(this::sendReply);
        view.setRequestDetailsAction(this::requestDetails);
        view.setCloseTicketAction(this::closeTicket);
        load(ticket, viewerReported);
    }

    /**
     * Opens the detail of a ticket in its own window, over the window on top of
     * the chain.
     *
     * @param chain          chain of views the window belongs to.
     * @param root           composition root of the application.
     * @param ticket         ticket to show.
     * @param viewerReported whether the user of the session opened or reported
     *                       it.
     * @param onChange       action to run after the ticket changes.
     * @return the window that was opened.
     */
    public static TicketDetailView open(ViewChain chain, CompositionRoot root, Ticket ticket, boolean viewerReported,
            Runnable onChange) {
        return open(chain, root, ticket, viewerReported, false, onChange);
    }

    /**
     * Opens the detail of any ticket for the administrator in its own window,
     * over the window on top of the chain.
     *
     * @param chain    chain of views the window belongs to.
     * @param root     composition root of the application.
     * @param ticket   ticket to show.
     * @param onChange action to run after the ticket changes.
     * @return the window that was opened.
     */
    public static TicketDetailView openForAdmin(ViewChain chain, CompositionRoot root, Ticket ticket,
            Runnable onChange) {
        return open(chain, root, ticket, false, true, onChange);
    }

    /**
     * Creates the detail of any ticket for the administrator as a panel, to be
     * shown inside another window (the right side of the latest tickets).
     *
     * @param root     composition root of the application.
     * @param ticket   ticket to show.
     * @param onChange action to run after the ticket changes.
     * @param onClose  action to run when the administrator closes the detail.
     * @return the panel with the detail, already loaded.
     */
    public static TicketDetailPanel embedForAdmin(CompositionRoot root, Ticket ticket, Runnable onChange,
            Runnable onClose) {
        assert root != null : "the root cannot be null";
        assert onClose != null : "the action cannot be null";

        TicketDetailViewModel model = new TicketDetailViewModel();
        TicketDetailPanel panel = new TicketDetailPanel(model, true);
        panel.setCloseAction(onClose);
        new TicketDetailController(root.tickets, root.employees, root.session, root.clock, ticket, false, true,
                model, panel, onChange);
        return panel;
    }

    private static TicketDetailView open(ViewChain chain, CompositionRoot root, Ticket ticket,
            boolean viewerReported, boolean admin, Runnable onChange) {
        assert chain != null : "the chain cannot be null";
        assert root != null : "the root cannot be null";

        TicketDetailViewModel model = new TicketDetailViewModel();
        TicketDetailView window = new TicketDetailView(chain, model);
        new TicketDetailController(root.tickets, root.employees, root.session, root.clock, ticket, viewerReported,
                admin, model, window.panel(), onChange);
        chain.attach(window, window::retranslate);
        window.setVisible(true);
        return window;
    }

    /** Loads the names, the conversation and the history of the ticket. */
    private void load(Ticket ticket, boolean viewerReported) {
        try {
            Map<Long, String> facilities = new HashMap<>();
            tickets.listFacilities().forEach(facility -> facilities.put(facility.getId(), facility.getName()));
            Map<Long, String> people = new HashMap<>();
            employees.listColleagues()
                    .forEach(employee -> people.put(employee.id(), employee.fullName()));
            model.setContext(viewerId(), viewerReported, facilities, people);
            show(ticket);
        } catch (BusinessException error) {
            view.showError(error.getMessage());
        } catch (UnexpectedException fatal) {
            view.close();
            CrashDialog.show(fatal);
        }
    }

    /** Shows the ticket with its conversation and its history read again. */
    private void show(Ticket ticket) throws BusinessException {
        long viewer = viewerId();
        List<TicketComment> comments = admin ? tickets.listCommentsForAdmin(ticket.getId())
                : tickets.listComments(ticket.getId(), viewer);
        List<TicketHistoryEntry> history = admin ? tickets.listHistoryForAdmin(ticket.getId())
                : tickets.listHistory(ticket.getId(), viewer);
        model.setTicket(ticket, comments, history);
    }

    /** Sends the reply of the author: if the ticket was pending, it goes back to Assigned. */
    private void sendReply(String text) {
        run(() -> {
            Ticket updated = tickets.addComment(model.ticket().getId(), viewerId(), text);
            view.clearReply();
            return updated;
        });
    }

    /** Asks the author for more details, after the assignee writes the question. */
    private void requestDetails() {
        Ticket ticket = model.ticket();
        String author = TicketTexts.html(model.employeeName(ticket.getAuthorId()));
        Optional<String> question = view.ask(new TicketTextDialog.Request(
                Messages.format("ticket.request.title", TicketTexts.reference(ticket.getId())),
                null,
                Messages.format("ticket.request.intro", author),
                Messages.text("ticket.request.label"),
                Messages.text("ticket.request.hint"),
                Messages.format("ticket.request.footnote", author),
                Messages.text("ticket.request.send")));
        question.ifPresent(text -> run(() -> tickets.requestDetails(ticket.getId(), viewerId(), text)));
    }

    /** Closes the ticket for good, after the assignee writes the resolution. */
    private void closeTicket() {
        Ticket ticket = model.ticket();
        String me = TicketTexts.html(model.employeeName(viewerId()));
        Optional<String> resolution = view.ask(new TicketTextDialog.Request(
                Messages.format("ticket.close.title", TicketTexts.reference(ticket.getId())),
                Messages.text("ticket.close.warning"),
                null,
                Messages.text("ticket.close.label"),
                Messages.text("ticket.close.hint"),
                Messages.format("ticket.close.footnote", TicketTexts.status(ticket.getStatus()),
                        TicketTexts.status(TicketStatus.CLOSED), me,
                        TicketTexts.dateTime(LocalDateTime.now(clock))),
                Messages.text("ticket.close.confirm")));
        resolution.ifPresent(text -> run(() -> tickets.closeTicket(ticket.getId(), viewerId(), text)));
    }

    /**
     * Runs a change of the ticket, shows it again and tells the list.
     *
     * @param change change to run; it returns the ticket after it.
     */
    private void run(Change change) {
        try {
            Ticket updated = change.apply();
            show(updated);
            onChange.run();
        } catch (BusinessException error) {
            view.showError(error.getMessage());
        } catch (UnexpectedException fatal) {
            view.close();
            CrashDialog.show(fatal);
        }
    }

    /** @return the employee of the user of the session, 0 if there is none. */
    private long viewerId() {
        return session.employeeId().orElse(0L);
    }

    /** A change of the ticket that can break a business rule. */
    @FunctionalInterface
    private interface Change {
        Ticket apply() throws BusinessException;
    }
}