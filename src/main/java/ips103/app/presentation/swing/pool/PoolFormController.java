package ips103.app.presentation.swing.pool;

import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import ips103.app.domain.value.PoolParameter;
import ips103.app.presentation.swing.core.ErrorTexts;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.auth.session.Session;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.exceptions.UnexpectedException;
import ips103.app.service.pool.PoolMonitoringService;

/** Validates completed fields, then submits a complete draft without losing it on failure. */
public final class PoolFormController {
    private static final Logger LOG = LoggerFactory.getLogger(PoolFormController.class);
    private final PoolMonitoringService service;
    private final Session session;
    private final Long openedBy;
    private final long poolId;
    private final PoolFormPanel panel;
    private final PoolFormModel model = new PoolFormModel();
    private final Consumer<String> popup;
    private final Runnable close;
    private final Runnable onSaved;
    private boolean showingPopup;
    private boolean submitting;
    private boolean closed;

    /** The popup callback is supplied by the window, so validation can be tested without a display. */
    public PoolFormController(PoolMonitoringService service, Session session, long poolId,
            PoolFormPanel panel, Consumer<String> popup, Runnable close, Runnable onSaved) {
        this.service = service;
        this.session = session;
        this.openedBy = session.employeeId().orElse(null);
        this.poolId = poolId;
        this.panel = panel;
        this.popup = popup;
        this.close = close;
        this.onSaved = onSaved;
        panel.setActions(this::validate, this::submit, this::cancel);
    }

    private void validate(PoolParameter parameter) {
        if (showingPopup || submitting || closed)
            return;
        var field = model.check(parameter, panel.texts().get(parameter));
        panel.showCheck(parameter, field);
        if (!field.valid()) {
            showPopup(PoolTexts.parameter(parameter) + ": " + Messages.text(field.errorKey()));
            panel.focus(parameter);
        }
    }

    private void showPopup(String problems) {
        showingPopup = true;
        try {
            popup.accept(Messages.format("pool.input.reenter", problems));
        } finally {
            showingPopup = false;
        }
    }

    private void submit() {
        if (showingPopup || submitting || closed)
            return;
        panel.clearStatus();
        Map<PoolParameter, PoolFormModel.Field> checks = model.checkAll(panel.texts());
        checks.forEach(panel::showCheck);
        var invalid = checks.entrySet().stream().filter(entry -> !entry.getValue().valid()).toList();
        if (!invalid.isEmpty()) {
            showPopup(invalid.stream().map(entry -> PoolTexts.parameter(entry.getKey()) + ": "
                    + Messages.text(entry.getValue().errorKey())).collect(Collectors.joining("\n")));
            panel.focus(invalid.get(0).getKey());
            return;
        }
        // The development hub can switch the shared session while a draft is open.
        if (openedBy == null || !Objects.equals(openedBy, session.employeeId().orElse(null))) {
            panel.showStatus("denied.ANOTHER_SUBJECT");
            return;
        }
        submitting = true;
        panel.setBusy(true);
        boolean saved = false;
        try {
            service.recordMeasurement(poolId, model.readings(checks));
            saved = true;
        } catch (BusinessException error) {
            panel.showStatusText(ErrorTexts.of(error));
        } catch (UnexpectedException error) {
            LOG.error("Cannot save pool measurement for pool {}", poolId, error);
            panel.showStatus("pool.error.save");
        } finally {
            submitting = false;
            panel.setBusy(false);
        }
        if (saved) {
            closed = true;
            panel.saved();
            close.run();
            onSaved.run();
        }
    }

    private void cancel() {
        if (closed || submitting)
            return;
        closed = true;
        close.run();
    }
}
