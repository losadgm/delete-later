package ips103.app.presentation.swing.dashboard;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import ips103.app.CompositionRoot;
import ips103.app.domain.value.ReportingPeriod;
import ips103.app.domain.value.ReportingPeriod.Kind;
import ips103.app.presentation.swing.core.AccessGate;
import ips103.app.presentation.swing.core.ErrorTexts;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.swing.ticket.detail.TicketDetailController;
import ips103.app.presentation.utils.i18n.FacilityNames;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.dashboard.ClubDashboardService.ClubMetrics;
import ips103.app.service.dashboard.ClubDashboardService.FacilityUse;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.exceptions.UnexpectedException;
import ips103.app.service.facilitymap.FacilityMapService.FacilityTicket;

/**
 * Controller of the club dashboard: reads the metrics of the days chosen and the
 * tickets waiting to be resolved, and opens the ones the person takes part in.
 */
public final class ClubDashboardController {
    private static final Logger LOG = LoggerFactory.getLogger(ClubDashboardController.class);

    private final ViewChain chain;
    private final CompositionRoot root;
    private final ClubDashboardPanel panel;
    private OwnTickets ownTickets = OwnTickets.none();

    /**
     * Wires a dashboard to the use cases, measuring the month of today.
     *
     * @param chain chain of views the window belongs to.
     * @param root  composition root of the application.
     * @param panel the dashboard to control.
     */
    public ClubDashboardController(ViewChain chain, CompositionRoot root, ClubDashboardPanel panel) {
        assert chain != null && root != null && panel != null : "the dependencies cannot be null";
        this.chain = chain;
        this.root = root;
        this.panel = panel;
        panel.setPeriod(ReportingPeriod.containing(Kind.MONTH, LocalDate.now(root.clock)));
        panel.setShowAction(this::refresh);
        panel.setOpenTicketAction(this::openTicket);
    }

    /**
     * Opens the dashboard, or tells the session it may not see it.
     *
     * @param chain chain of views the window belongs to.
     * @param root  composition root of the application.
     * @return the window that was opened, empty when the session may not see it.
     */
    public static Optional<ClubDashboardView> open(ViewChain chain, CompositionRoot root) {
        ClubDashboardPanel panel = new ClubDashboardPanel(root.clock);
        ClubDashboardController controller = new ClubDashboardController(chain, root, panel);
        ClubDashboardView view = new ClubDashboardView(chain, panel, controller::refresh);
        if (!AccessGate.allows(AccessGate.parentOf(chain, view), root, "dashboard.title",
                Permission.VIEW_CLUB_DASHBOARD)) {
            view.dispose();
            return Optional.empty();
        }
        controller.refresh();
        chain.attach(view, view::retranslate);
        view.setVisible(true);
        return Optional.of(view);
    }

    /**
     * Reads the metrics of the days chosen and of the period before, to compare
     * them, and the tickets waiting to be resolved.
     */
    public void refresh() {
        try {
            ClubMetrics metrics = root.dashboard.metrics(panel.from(), panel.to());
            ReportingPeriod before = panel.period().previous();
            ClubMetrics previous = root.dashboard.metrics(before.from(), before.to());
            List<FacilityTicket> unresolved = root.facilityMap.tickets();
            ownTickets = OwnTickets.of(root);
            panel.showMetrics(new ComparedMetrics(panel.period(), metrics, previous));
            panel.showPending(pendingOf(unresolved, namesOf(metrics.facilities())));
        } catch (BusinessException error) {
            panel.showError(ErrorTexts.of(error));
        } catch (UnexpectedException failure) {
            LOG.error("Cannot read the metrics of the club", failure);
            panel.showError(Messages.text("dashboard.error.load"));
        }
    }

    /** The tickets waiting to be resolved, oldest first, saying which ones open. */
    private List<PendingTicket> pendingOf(List<FacilityTicket> unresolved, Map<Long, String> facilityNames) {
        return unresolved.stream()
                .sorted(Comparator.comparing(FacilityTicket::openedOn).thenComparingLong(FacilityTicket::ticketId))
                .map(ticket -> new PendingTicket(ticket.ticketId(),
                        facilityNames.getOrDefault(ticket.facilityId(), ""), ticket.type(), ticket.status(),
                        ticket.openedOn(), ownTickets.involvementIn(ticket.ticketId())))
                .toList();
    }

    private static Map<Long, String> namesOf(List<FacilityUse> facilities) {
        return facilities.stream()
                .collect(Collectors.toMap(FacilityUse::facilityId, facility -> FacilityNames.of(facility.name())));
    }

    /** Opens a ticket the employee signed in takes part in, and reads the dashboard again when it changes. */
    private void openTicket(long ticketId) {
        ownTickets.find(ticketId).ifPresent(ticket -> TicketDetailController.open(chain, root, ticket,
                ownTickets.reported(ticketId), this::refresh));
    }
}
