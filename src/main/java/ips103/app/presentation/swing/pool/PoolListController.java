package ips103.app.presentation.swing.pool;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import ips103.app.CompositionRoot;
import ips103.app.presentation.swing.core.AccessGate;
import ips103.app.presentation.swing.core.ErrorTexts;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.swing.pool.PoolListPanel.PoolRow;
import ips103.app.presentation.swing.pool.PoolListPanel.Status;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.exceptions.UnexpectedException;
import ips103.app.service.pool.PoolMonitoringService;

/** Loads the latest measurement for each pool and opens fresh drafts. */
public final class PoolListController {
    private static final Logger LOG = LoggerFactory.getLogger(PoolListController.class);
    private final PoolMonitoringService service;
    private final PoolListPanel panel;
    private final BiConsumer<PoolRow, Runnable> openForm;

    public PoolListController(PoolMonitoringService service, PoolListPanel panel, BiConsumer<PoolRow, Runnable> openForm) {
        this.service = service;
        this.panel = panel;
        this.openForm = openForm;
        panel.setMonitorAction(this::monitor);
    }

    public static Optional<PoolListView> open(ViewChain chain, CompositionRoot root) {
        var panel = new PoolListPanel();
        var controller = new PoolListController(root.poolMonitoring, panel, (pool, refresh) -> {
            var form = new PoolFormPanel(pool.name());
            var dialog = new PoolFormView(chain, form);
            new PoolFormController(root.poolMonitoring, root.session, pool.id(), form,
                    dialog::showInputError, dialog::dispose, refresh);
            chain.attach(dialog, dialog::retranslate);
            dialog.setVisible(true);
        });
        var view = new PoolListView(chain, panel, controller::refresh);
        if (!AccessGate.allows(AccessGate.parentOf(chain, view), root, "pool.list.title", Permission.MONITOR_POOL)
                || root.session.employeeId().isEmpty()) {
            view.dispose();
            return Optional.empty();
        }
        controller.refresh();
        chain.attach(view, view::retranslate);
        view.setVisible(true);
        return Optional.of(view);
    }

    public void refresh() {
        try {
            var rows = new ArrayList<PoolRow>();
            for (var pool : service.listPools()) {
                var latest = service.latestMeasurement(pool.getId());
                Status status = latest.map(measurement ->
                        measurement.readings().concerningParameters().isEmpty() ? Status.ACCEPTABLE : Status.ATTENTION)
                        .orElse(Status.UNMEASURED);
                rows.add(new PoolRow(pool.getId(), pool.getName(), status));
            }
            panel.setPools(rows);
        } catch (BusinessException error) {
            panel.setPools(List.of());
            panel.showError(ErrorTexts.of(error));
        } catch (UnexpectedException error) {
            LOG.error("Cannot load pool monitoring data", error);
            panel.setPools(List.of());
            panel.showFailure("pool.error.load");
        }
    }

    private void monitor(PoolRow pool) {
        try {
            // Recheck the service authorization before exposing a new draft.
            service.latestMeasurement(pool.id());
            openForm.accept(pool, this::refresh);
        } catch (BusinessException error) {
            refresh();
            panel.showError(ErrorTexts.of(error));
        } catch (UnexpectedException error) {
            LOG.error("Cannot open pool {}", pool.id(), error);
            panel.showFailure("pool.error.load");
        }
    }
}
