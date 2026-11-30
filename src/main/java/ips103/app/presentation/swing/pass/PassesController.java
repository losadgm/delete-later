package ips103.app.presentation.swing.pass;

import ips103.app.presentation.swing.core.ErrorTexts;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.BiConsumer;
import javax.swing.SwingWorker;
import javax.swing.JOptionPane;
import ips103.app.CompositionRoot;
import ips103.app.domain.value.PassPaymentMethod;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.auth.session.Principal;
import ips103.app.service.auth.session.Session;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.exceptions.AccessDeniedException;
import ips103.app.service.pass.PassService;
import ips103.app.service.pass.QuoteChangedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Background service calls with event-thread state and stale-result protection. */
public final class PassesController {
    private static final Logger LOG = LoggerFactory.getLogger(PassesController.class);
    private final PassService service;
    private final Session session;
    private final Principal openedBy;
    private final Long memberId;
    private final PassesPanel panel;
    private final PassesViewModel model;
    private final Tasks tasks;
    private long historyRevision;
    private long facilityRevision;
    private boolean closed;

    /** Injectable completion scheduler permits deterministic headless tests. */
    public interface Tasks {
        <T> void run(Callable<T> operation, BiConsumer<T, Exception> completed);
    }
    public PassesController(PassService service, Session session, PassesPanel panel) {
        this(service, session, panel, new BackgroundTasks());
    }
    public PassesController(PassService service, Session session, PassesPanel panel, Tasks tasks) {
        this.service = service;
        this.session = session;
        this.panel = panel;
        this.model = panel.model();
        this.tasks = tasks;
        openedBy = session.principal().orElse(null);
        memberId = session.memberId().orElse(null);
        panel.setActions(this::quantity, this::payment, this::facility, this::loadFacilities, this::buy, this::refresh);
        refresh();
    }
    public static Optional<PassesView> open(ViewChain chain, CompositionRoot root) {
        if (root.session.memberId().isEmpty()
                || !root.authorization.has(Permission.VIEW_OWN_PASSES)) {
            String reason = root.session.user().isEmpty()
                    ? Messages.text("denied.NO_SESSION")
                    : Messages.text("passes.noMembership");
            chain.current().ifPresent(parent -> JOptionPane.showMessageDialog(parent, reason,
                    Messages.text("passes.title"), JOptionPane.WARNING_MESSAGE));
            return Optional.empty();
        }
        var panel = new PassesPanel();
        var controller = new PassesController(root.passes, root.session, panel);
        var view = new PassesView(chain, panel, controller);
        chain.attach(view, view::retranslate);
        view.setVisible(true);
        return Optional.of(view);
    }
    public void close() { closed = true; model.revision++; historyRevision++; facilityRevision++; }
    public boolean checkSession() {
        if (closed) return false;
        if (memberId == null || openedBy == null || !Objects.equals(openedBy, session.principal().orElse(null))) {
            model.revoke();
            panel.clearHistory();
            panel.render();
            return false;
        }
        return !model.blocked;
    }
    void quantity(int index, int value) {
        if (!checkSession() || !model.editable()) return;
        model.quantities[index] = value;
        quote();
    }
    void facility(long facilityId) {
        if (!checkSession() || !model.editable() || model.loadingFacilities) return;
        model.facilityId = model.facilities.stream().anyMatch(choice -> choice.id() == facilityId) ? facilityId : 0;
        quote();
    }
    private void quote() {
        model.error = () -> "";
        model.quote = null;
        long revision = ++model.revision;
        var cart = model.cart();
        boolean validCart = cart.validate().isValid();
        model.quoting = validCart && !model.loadingFacilities && model.selectedFacility() != null;
        if (!model.quoting) {
            if (!validCart && java.util.Arrays.stream(model.quantities).anyMatch(q -> q != 0))
                model.error = () -> Messages.format("passes.cartLimit", ips103.app.domain.value.PassCart.MAX_BUNDLES);
            panel.render();
            return;
        }
        panel.render();
        long facilityId = model.facilityId;
        tasks.run(() -> {
            requireSession();
            return service.quote(memberId, facilityId, cart);
        }, (result, error) -> {
            if (!checkSession() || revision != model.revision) return;
            model.quoting = false;
            if (error == null) {
                model.quote = result;
            }
            else model.error = () -> message(error);
            panel.render();
        });
    }
    void loadFacilities() {
        if (!checkSession() || !model.editable() || model.loadingFacilities) return;
        long revision = ++facilityRevision;
        model.loadingFacilities = true;
        model.facilityError = () -> "";
        model.quote = null;
        model.quoting = false;
        model.revision++;
        panel.render();
        tasks.run(() -> { requireSession(); return service.listFacilities(); }, (facilities, error) -> {
            if (!checkSession() || revision != facilityRevision) return;
            model.loadingFacilities = false;
            if (error == null) {
                model.facilitiesLoaded = true;
                model.facilities = facilities.stream().map(facility ->
                        new PassesViewModel.FacilityChoice(facility.getId(), facility.getName())).toList();
                if (model.selectedFacility() == null) model.facilityId = 0;
                quote();
            } else {
                LOG.warn("Cannot load purchase facilities", error);
                model.facilityError = () -> Messages.text("passes.facilitiesFailed");
                panel.render();
            }
        });
    }
    void payment(PassPaymentMethod method) {
        if (!checkSession() || !model.editable()) return;
        model.method = method;
        panel.render();
    }
    void buy() {
        if (!checkSession() || !model.canBuy()) return;
        var request = model.submission();
        model.buying = true;
        model.success = null;
        model.error = () -> "";
        historyRevision++; // A pre-purchase history result cannot overwrite the committed balance.
        model.loadingHistory = false;
        panel.render();
        tasks.run(() -> {
            requireSession();
            return service.purchase(memberId, request.facilityId(), request.cart(), request.method(), request.totalCents(), request.token());
        }, (result, error) -> {
            if (!checkSession()) return;
            model.buying = false;
            if (error == null) {
                model.resetAfterSuccess(result);
                panel.clearHistory();
                panel.render();
                refresh();
            } else {
                if (error instanceof BusinessException) model.pending = null;
                if (error instanceof QuoteChangedException changed) {
                    model.quote = changed.currentQuote();
                    model.error = () -> Messages.text("passes.priceChanged");
                } else if (error instanceof BusinessException) model.error = () -> message(error);
                else {
                    LOG.error("Pass purchase completion could not be confirmed", error);
                    model.error = () -> Messages.text("passes.uncertain");
                }
                panel.render();
            }
        });
    }
    public void refresh() {
        if (!checkSession() || model.buying || model.loadingHistory) return;
        if (model.pending == null && (!model.facilitiesLoaded || model.facilities.isEmpty()
                || !model.facilityError.get().isEmpty())) loadFacilities();
        if (model.quote == null && !model.quoting && model.pending == null && model.cart().validate().isValid())
            quantity(0, model.quantities[0]);
        long revision = ++historyRevision;
        model.loadingHistory = true;
        model.historyError = () -> "";
        panel.render();
        tasks.run(() -> { requireSession(); return service.myPasses(memberId); }, (history, error) -> {
            if (!checkSession() || revision != historyRevision) return;
            model.loadingHistory = false;
            if (error == null) panel.showHistory(history);
            else {
                LOG.warn("Cannot refresh pass history", error);
                model.historyError = model.success == null ? () -> message(error)
                        : () -> Messages.text("passes.reloadFailed");
            }
            panel.render();
        });
    }
    private void requireSession() throws BusinessException {
        if (memberId == null || !Objects.equals(openedBy, session.principal().orElse(null)))
            throw new AccessDeniedException(AccessDeniedException.Reason.ANOTHER_SUBJECT,
                    Messages.text("denied.ANOTHER_SUBJECT"));
    }
    private static String message(Exception error) {
        if (error instanceof BusinessException business) return ErrorTexts.of(business);
        LOG.warn("Cannot load pass information", error);
        return Messages.text("passes.loadFailed");
    }
    private static final class BackgroundTasks implements Tasks {
        @Override public <T> void run(Callable<T> operation, BiConsumer<T, Exception> completed) {
            new SwingWorker<T, Void>() {
                @Override protected T doInBackground() throws Exception { return operation.call(); }
                @Override protected void done() {
                    try { completed.accept(get(), null); }
                    catch (InterruptedException error) { Thread.currentThread().interrupt(); completed.accept(null, error); }
                    catch (ExecutionException error) {
                        Throwable cause = error.getCause();
                        completed.accept(null, cause instanceof Exception exception ? exception : new IllegalStateException(cause));
                    }
                }
            }.execute();
        }
    }
}
