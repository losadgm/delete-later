package ips103.app.presentation.swing.personaldata;

import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import ips103.app.CompositionRoot;
import ips103.app.presentation.swing.core.AccessGate;
import ips103.app.presentation.swing.core.ErrorTexts;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.exceptions.UnexpectedException;

/**
 * Controller of the record of processing activities: reads every request over
 * personal data when the window opens and whenever the administrator asks again.
 */
public final class ProcessingRecordController {
    private static final Logger LOG = LoggerFactory.getLogger(ProcessingRecordController.class);

    private final CompositionRoot root;
    private final ProcessingRecordPanel panel;

    /**
     * Wires the panel to the use cases.
     *
     * @param root  composition root of the application.
     * @param panel the panel to control.
     */
    ProcessingRecordController(CompositionRoot root, ProcessingRecordPanel panel) {
        assert root != null && panel != null : "the dependencies cannot be null";
        this.root = root;
        this.panel = panel;
        panel.setRefreshAction(this::refresh);
    }

    /**
     * Opens the record, or tells the session it may not consult it.
     *
     * @param chain chain of views the window belongs to.
     * @param root  composition root of the application.
     * @return the window that was opened, empty when the session may not consult it.
     */
    public static Optional<ProcessingRecordView> open(ViewChain chain, CompositionRoot root) {
        ProcessingRecordPanel panel = new ProcessingRecordPanel(PrivacyContact.configured());
        ProcessingRecordView view = new ProcessingRecordView(chain, panel);
        if (!AccessGate.allows(AccessGate.parentOf(chain, view), root, "processing.title",
                Permission.MANAGE_PERSONAL_DATA)) {
            view.dispose();
            return Optional.empty();
        }
        new ProcessingRecordController(root, panel).refresh();
        chain.attach(view, view::retranslate);
        view.setVisible(true);
        return Optional.of(view);
    }

    /** Reads every request again. */
    void refresh() {
        try {
            panel.showHistory(root.personalDataRequests.history());
        } catch (BusinessException error) {
            panel.showError(ErrorTexts.of(error));
        } catch (UnexpectedException failure) {
            LOG.error("Cannot read the requests over personal data", failure);
            panel.showError(Messages.text("processing.error.load"));
        }
    }
}
