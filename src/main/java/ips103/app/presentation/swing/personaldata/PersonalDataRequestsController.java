package ips103.app.presentation.swing.personaldata;

import java.awt.Window;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Optional;

import javax.swing.JOptionPane;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import ips103.app.CompositionRoot;
import ips103.app.domain.value.PersonalDataRight;
import ips103.app.presentation.swing.core.AccessGate;
import ips103.app.presentation.swing.core.ErrorTexts;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.exceptions.UnexpectedException;
import ips103.app.service.personaldata.PersonalDataRequestService.PendingRequest;

/**
 * Controller of the requests over personal data that wait for the administrator:
 * lists them, registers the erasure of someone without an account and carries them
 * out.
 */
public final class PersonalDataRequestsController {
    private static final Logger LOG = LoggerFactory.getLogger(PersonalDataRequestsController.class);

    private final CompositionRoot root;
    private final PersonalDataRequestsPanel panel;

    /**
     * Wires the panel to the use cases.
     *
     * @param root  composition root of the application.
     * @param panel the panel to control.
     */
    PersonalDataRequestsController(CompositionRoot root, PersonalDataRequestsPanel panel) {
        assert root != null && panel != null : "the dependencies cannot be null";
        this.root = root;
        this.panel = panel;
        panel.setRefreshAction(this::refresh);
        panel.setRegisterAction(this::register);
    }

    /**
     * Opens the requests, or tells the session it may not handle them.
     *
     * @param chain chain of views the window belongs to.
     * @param root  composition root of the application.
     * @return the window that was opened, empty when the session may not handle them.
     */
    public static Optional<PersonalDataRequestsView> open(ViewChain chain, CompositionRoot root) {
        PersonalDataRequestsPanel panel = new PersonalDataRequestsPanel();
        PersonalDataRequestsView view = new PersonalDataRequestsView(chain, panel);
        if (!AccessGate.allows(AccessGate.parentOf(chain, view), root, "personaldata.requests.title",
                Permission.MANAGE_PERSONAL_DATA)) {
            view.dispose();
            return Optional.empty();
        }
        PersonalDataRequestsController controller = new PersonalDataRequestsController(root, panel);
        panel.setCarryOutAction(request -> controller.askToCarryOut(view, request));
        panel.setRejectAction(controller::reject);
        panel.setDownloadAction(typed -> {
            String name = Messages.format("personaldata.requests.download.file",
                    typed.trim().replaceAll("[^A-Za-z0-9]", ""), LocalDate.now(root.clock).toString());
            Optional<Path> target = view.chooseFile(name);
            if (target.isPresent() && controller.download(typed, target.get()))
                JOptionPane.showMessageDialog(view, Messages.format("personaldata.requests.download.done",
                        target.get().toString()), Messages.text("personaldata.requests.download.title"),
                        JOptionPane.INFORMATION_MESSAGE);
        });
        controller.refresh();
        chain.attach(view, view::retranslate);
        view.setVisible(true);
        return Optional.of(view);
    }

    /** Reads the pending requests again. */
    void refresh() {
        try {
            panel.showRequests(root.personalDataRequests.pending(), LocalDate.now(root.clock));
        } catch (BusinessException error) {
            panel.showError(ErrorTexts.of(error));
        } catch (UnexpectedException failure) {
            LOG.error("Cannot read the pending requests over personal data", failure);
            panel.showError(Messages.text("personaldata.requests.error.load"));
        }
    }

    /**
     * Registers the erasure of the person with the NIF typed, on their behalf.
     *
     * @param nif what was typed.
     */
    void register(String nif) {
        try {
            root.personalDataRequests.registerErasure(nif);
        } catch (BusinessException error) {
            panel.showRegisterError(ErrorTexts.of(error));
            return;
        } catch (UnexpectedException failure) {
            LOG.error("Cannot register an erasure", failure);
            panel.showRegisterError(Messages.text("personaldata.requests.error.act"));
            return;
        }
        panel.clearRegister();
        refresh();
    }

    /**
     * Saves everything the club holds about the person with the NIF typed in a file,
     * for the administrator to hand over on their behalf.
     *
     * @param nif    what was typed.
     * @param target the file to write.
     * @return {@code true} once the file is written.
     */
    boolean download(String nif, Path target) {
        try {
            Files.write(target, root.personalDataRequests.exportFor(nif));
        } catch (BusinessException error) {
            panel.showRegisterError(ErrorTexts.of(error));
            return false;
        } catch (UnexpectedException | IOException failure) {
            LOG.error("Cannot save the data of a person in {}", target, failure);
            panel.showRegisterError(Messages.text("personaldata.requests.download.error"));
            return false;
        }
        panel.clearRegister();
        return true;
    }

    /**
     * Asks the administrator to confirm what the request does to the person, and
     * carries it out.
     *
     * @param owner   window the question is shown over.
     * @param pending the request to carry out.
     */
    private void askToCarryOut(Window owner, PendingRequest pending) {
        String who = Messages.format("personaldata.requests.who", pending.person().getName(),
                pending.person().getSurname());
        boolean erasure = pending.request().getKind() == PersonalDataRight.ERASE;
        String question = erasure ? Messages.format("personaldata.requests.carryOut.confirm", who)
                : Messages.format("personaldata.requests.apply.confirm", who, pending.request().getDetail());
        String title = Messages.text(erasure ? "personaldata.requests.carryOut.title"
                : "personaldata.requests.apply.title");
        if (JOptionPane.showConfirmDialog(owner, question, title, JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION)
            carryOut(pending);
    }

    /**
     * Carries out a request, an erasure or a change of NIF, and reads the requests
     * again.
     *
     * @param pending the request to carry out.
     * @return {@code true} once it is carried out.
     */
    boolean carryOut(PendingRequest pending) {
        long id = pending.request().getId();
        return act(id, () -> {
            if (pending.request().getKind() == PersonalDataRight.ERASE)
                root.personalDataRequests.carryOutErasure(id);
            else
                root.personalDataRequests.applyNifChange(id);
        });
    }

    /**
     * Turns down a change of NIF and reads the requests again.
     *
     * @param pending the request to turn down.
     * @return {@code true} once it is turned down.
     */
    boolean reject(PendingRequest pending) {
        long id = pending.request().getId();
        return act(id, () -> root.personalDataRequests.rejectNifChange(id));
    }

    /** Runs what the administrator decided over a request, telling why it failed. */
    private boolean act(long requestId, Decision decision) {
        try {
            decision.run();
        } catch (BusinessException error) {
            panel.showError(ErrorTexts.of(error));
            return false;
        } catch (UnexpectedException failure) {
            LOG.error("Cannot handle request {}", requestId, failure);
            panel.showError(Messages.text("personaldata.requests.error.act"));
            return false;
        }
        refresh();
        return true;
    }

    /** What the administrator decided, run against the use cases. */
    @FunctionalInterface
    private interface Decision {
        void run() throws BusinessException;
    }
}
