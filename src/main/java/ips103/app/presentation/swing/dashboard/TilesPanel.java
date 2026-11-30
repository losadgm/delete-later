package ips103.app.presentation.swing.dashboard;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import javax.swing.JPanel;

import ips103.app.domain.value.ReportingPeriod;
import ips103.app.presentation.swing.dashboard.Trend.Better;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.dashboard.ClubDashboardService.ClubMetrics;
import net.miginfocom.swing.MigLayout;

/**
 * The headline figures of the club, three to a row: sales and use above, members
 * and tickets below, each with how it changed.
 */
final class TilesPanel extends JPanel {
    private static final long serialVersionUID = 1L;

    private final transient Clock clock;
    private final Tile passes = new Tile();
    private final Tile revenue = new Tile();
    private final Tile utilization = new Tile();
    private final Tile usesPerMember = new Tile();
    private final Tile opened = new Tile();
    private final Tile unresolved = new Tile();
    private transient Optional<ComparedMetrics> shown = Optional.empty();

    /**
     * Creates the tiles, empty.
     *
     * @param clock tells whether the period has ended.
     */
    TilesPanel(Clock clock) {
        super(new MigLayout("insets 0, fillx, wrap 3", "[grow,fill,sg tile]12[grow,fill,sg tile]12[grow,fill,sg tile]",
                "[]12[]"));
        assert clock != null : "the clock is needed";
        this.clock = clock;
        setOpaque(false);
        for (Tile tile : tiles())
            add(tile, "growx, wmin 0");
        retranslate();
    }

    /** @return the tiles, in the order they are shown. */
    List<Tile> tiles() {
        return List.of(passes, revenue, utilization, usesPerMember, opened, unresolved);
    }

    /**
     * Shows the figures of a period and how they changed since the period before.
     *
     * @param compared the metrics of the period and of the one before.
     */
    void show(ComparedMetrics compared) {
        shown = Optional.of(compared);
        ClubMetrics now = compared.current();
        ClubMetrics before = compared.previous();
        String against = against(compared.period());
        int days = now.passes().perDay().size();
        long revenueCents = now.passes().revenueCents();

        passes.show(String.valueOf(now.passes().sold()), Messages.format("dashboard.tile.passes.detail", days));
        passes.showChange(Trend.of(now.passes().sold(), before.passes().sold(), Better.MORE, TilesPanel::count),
                against);
        revenue.show(DashboardTexts.money(revenueCents),
                Messages.format("dashboard.tile.revenue.detail", DashboardTexts.money(revenueCents / days)));
        revenue.showChange(Trend.of(revenueCents, before.passes().revenueCents(), Better.MORE,
                cents -> DashboardTexts.money((long) cents)), against);
        utilization.show(DashboardTexts.percent(now.averageUtilization()),
                Messages.format("dashboard.tile.utilization.detail", now.facilities().size()));
        utilization.showChange(Trend.ofShare(now.averageUtilization(), before.averageUtilization()), against);
        usesPerMember.show(DashboardTexts.decimal(now.members().usesPerMember()),
                Messages.format("dashboard.tile.usesPerMember.detail", now.members().usesSpent(),
                        now.members().activeMembers()));
        usesPerMember.showChange(Trend.of(now.members().usesPerMember(), before.members().usesPerMember(),
                Better.MORE, DashboardTexts::decimal), against);
        opened.show(String.valueOf(now.tickets().opened()),
                Messages.format("dashboard.tile.opened.detail", now.tickets().closed()));
        opened.showChange(Trend.of(now.tickets().opened(), before.tickets().opened(), Better.LESS,
                TilesPanel::count), against);
        unresolved.show(String.valueOf(now.tickets().unresolvedAtEnd()), unresolvedDetail(compared.period()));
        unresolved.showChange(Trend.of(now.tickets().unresolvedAtEnd(), before.tickets().unresolvedAtEnd(),
                Better.LESS, TilesPanel::count), against);
    }

    /** Applies the language in use, figures included. */
    void retranslate() {
        passes.setCaption(Messages.text("dashboard.tile.passes"));
        revenue.setCaption(Messages.text("dashboard.tile.revenue"));
        utilization.setCaption(Messages.text("dashboard.tile.utilization"));
        usesPerMember.setCaption(Messages.text("dashboard.tile.usesPerMember"));
        opened.setCaption(Messages.text("dashboard.tile.opened"));
        unresolved.setCaption(Messages.text("dashboard.tile.unresolved"));
        shown.ifPresent(this::show);
    }

    /** What the figures are compared with: the week, month or year before, or the days before a range. */
    private static String against(ReportingPeriod period) {
        return Messages.format("dashboard.change." + period.kind().name(), period.length());
    }

    /** The tickets waiting now while the period lasts, or when its last day ended. */
    private String unresolvedDetail(ReportingPeriod period) {
        return period.to().isBefore(LocalDate.now(clock))
                ? Messages.format("dashboard.tile.unresolved.ended", DashboardTexts.day(period.to()))
                : Messages.text("dashboard.tile.unresolved.detail");
    }

    private static String count(double amount) {
        return String.valueOf(Math.round(amount));
    }
}
