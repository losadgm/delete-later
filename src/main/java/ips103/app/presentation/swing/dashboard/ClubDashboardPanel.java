package ips103.app.presentation.swing.dashboard;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.time.Clock;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.LongConsumer;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JToggleButton;

import ips103.app.domain.value.FacilityType;
import ips103.app.domain.value.ReportingPeriod;
import ips103.app.domain.value.ReportingPeriod.Kind;
import ips103.app.presentation.swing.ticket.Notice;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.dashboard.ClubDashboardService.ClubMetrics;
import net.miginfocom.swing.MigLayout;

/**
 * The club dashboard: the days measured, the headline figures, the sales of each
 * day, the use of each facility and the tickets.
 *
 * <p>
 * It only paints and tells what is pressed: {@link ClubDashboardController} talks
 * to the use cases.
 */
public final class ClubDashboardPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final Color CARD_BORDER = new Color(0xD4D2CA);
    private static final Color MUTED = new Color(0x6B6B66);

    private final JLabel title = new JLabel();
    private final JLabel subtitle = new JLabel();
    private final PeriodPicker picker;
    private final Notice error = new Notice(Notice.Kind.ERROR);
    private final TilesPanel tiles;
    private final ChartFilters filters = new ChartFilters();
    private final JLabel revenueTitle = new JLabel();
    private final EnumMap<SalesMeasure, JToggleButton> measures = new EnumMap<>(SalesMeasure.class);
    private final BarChart revenue = new BarChart(SalesMeasure.REVENUE::scale);
    private final JLabel revenueLegend = new JLabel();
    private final JLabel useTitle = new JLabel();
    private final MeterBars use = new MeterBars();
    private final JLabel useLegend = new JLabel();
    private final TicketsPanel tickets = new TicketsPanel();
    private SalesMeasure measure = SalesMeasure.REVENUE;
    private transient Optional<ComparedMetrics> shown = Optional.empty();

    /**
     * Creates the dashboard without figures.
     *
     * @param clock clock of the application, which tells the calendar what today is.
     */
    public ClubDashboardPanel(Clock clock) {
        super(new BorderLayout());
        assert clock != null : "the clock is needed";
        picker = new PeriodPicker(clock);
        tiles = new TilesPanel(clock);
        filters.onChange(this::showCharts);
        ButtonGroup group = new ButtonGroup();
        for (SalesMeasure each : SalesMeasure.values()) {
            JToggleButton tab = new JToggleButton();
            tab.addActionListener(event -> measure(each));
            group.add(tab);
            measures.put(each, tab);
        }
        measures.get(measure).setSelected(true);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));
        subtitle.setForeground(MUTED);
        revenueTitle.setFont(revenueTitle.getFont().deriveFont(Font.BOLD));
        useTitle.setFont(useTitle.getFont().deriveFont(Font.BOLD));
        revenueLegend.setForeground(MUTED);
        useLegend.setForeground(MUTED);
        revenueLegend.setVisible(false);
        useLegend.setVisible(false);

        JPanel content = new JPanel(new MigLayout("wrap 1, fillx, insets 16 20 16 20, hidemode 2", "[grow,fill]",
                "[]2[]12[]8[]16[]16[]8[]16[]"));
        content.add(title);
        content.add(subtitle);
        content.add(picker, "growx");
        content.add(error, "growx");
        content.add(tiles, "growx");
        content.add(filters, "growx");
        content.add(charts(), "growx");
        content.add(tickets, "growx");
        JScrollPane scroll = new JScrollPane(content);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        add(scroll, BorderLayout.CENTER);
        retranslate();
    }

    /**
     * Connects what choosing other days does.
     *
     * @param action reads the metrics of the days chosen.
     */
    public void setShowAction(Runnable action) {
        picker.onChange(action);
    }

    /**
     * Connects what a click on a ticket of the list does.
     *
     * @param action receives the id of the ticket.
     */
    public void setOpenTicketAction(LongConsumer action) {
        tickets.setOpenAction(action);
    }

    /** @return the button that reads the days between two dates, the default one of the window. */
    public JButton showButton() {
        return picker.showButton();
    }

    /** @return how the days measured are chosen. */
    public Kind kind() {
        return picker.kind();
    }

    /** @return the first day chosen. */
    public LocalDate from() {
        return picker.from();
    }

    /** @return the last day chosen. */
    public LocalDate to() {
        return picker.to();
    }

    /** @return the week, month, year or days chosen, whose days may be out of order in a range. */
    public ReportingPeriod period() {
        return picker.period();
    }

    /**
     * Chooses a week, a month, a year or a range, without reading it.
     *
     * @param period the period.
     */
    public void setPeriod(ReportingPeriod period) {
        assert period != null : "the period cannot be null";
        picker.choose(period);
    }

    /**
     * Chooses the days between two dates, without reading them.
     *
     * @param first first day.
     * @param last  last day, which may come before the first, as someone may type it.
     */
    public void setRange(LocalDate first, LocalDate last) {
        assert first != null && last != null : "the days cannot be null";
        picker.chooseRange(first, last);
    }

    /**
     * Shows the metrics of the days chosen, how each figure changed since the period
     * before, and clears any error.
     *
     * @param compared the metrics of the period and of the one before.
     */
    public void showMetrics(ComparedMetrics compared) {
        shown = Optional.of(compared);
        error.hideNotice();
        tiles.show(compared);
        showCharts();
        tickets.showStats(compared.current().tickets());
    }

    /**
     * Shows the tickets waiting to be resolved.
     *
     * @param pending the tickets, in the order they are listed.
     */
    public void showPending(List<PendingTicket> pending) {
        tickets.showPending(pending);
    }

    /**
     * Says why the metrics could not be read, under the days chosen.
     *
     * @param text what went wrong, in the language in use.
     */
    public void showError(String text) {
        error.show("", text);
    }

    /** @return the error shown, empty when there is none. */
    public Optional<String> errorShown() {
        return error.isVisible() ? Optional.of(error.plainText()) : Optional.empty();
    }

    /** Applies the language in use without reading the metrics again. */
    public void retranslate() {
        title.setText(Messages.text("dashboard.title"));
        subtitle.setText(Messages.text("dashboard.subtitle"));
        picker.retranslate();
        filters.retranslate();
        revenueTitle.setText(Messages.text("dashboard.revenue.title"));
        measures.forEach((each, tab) -> tab.setText(Messages.text("dashboard.sales." + each.name())));
        useTitle.setText(Messages.text("dashboard.use.title"));
        tiles.retranslate();
        tickets.retranslate();
        shown.ifPresent(this::showMetrics);
    }

    /** @return the bars of the pass sales shown. */
    List<BarChart.Bar> salesBars() {
        return revenue.bars();
    }

    /** @return the meters of the use of the facilities shown. */
    List<MeterBars.Meter> useMeters() {
        return use.meters();
    }

    /** @return the headline figures, in the order they are shown (for tests). */
    List<Tile> tiles() {
        return tiles.tiles();
    }

    /** @return the period picker (for tests). */
    PeriodPicker picker() {
        return picker;
    }

    /** @return the filters of the graphs (for tests). */
    ChartFilters filters() {
        return filters;
    }

    /** @return the button that makes the bars measure something (for tests). */
    JToggleButton measureButton(SalesMeasure each) {
        return measures.get(each);
    }

    /** The graphs of the types of facility chosen, beside the period before when it is compared. */
    private void showCharts() {
        shown.ifPresent(compared -> {
            Set<FacilityType> types = filters.types();
            boolean comparing = filters.comparing();
            ClubMetrics before = compared.previous();
            String beforeName = PeriodPicker.nameOf(compared.period().previous());
            revenue.setScaleText(measure::scale);
            revenue.setBars(DashboardCharts.salesBars(compared.current().passesOf(types),
                    comparing ? Optional.of(before.passesOf(types)) : Optional.empty(), measure));
            use.setMeters(DashboardCharts.useMeters(compared.current().facilities(), types,
                    comparing ? Optional.of(before.facilities()) : Optional.empty(), beforeName));
            revenueLegend.setText(Messages.format("dashboard.revenue.legend", beforeName));
            useLegend.setText(Messages.format("dashboard.use.legend", beforeName));
            revenueLegend.setVisible(comparing);
            useLegend.setVisible(comparing);
        });
    }

    private void measure(SalesMeasure chosen) {
        measure = chosen;
        measures.forEach((each, tab) -> tab.setSelected(each == chosen));
        showCharts();
    }

    /** The sales of each day and the use of each facility, side by side. */
    private JPanel charts() {
        JPanel charts = new JPanel(new MigLayout("insets 0, fill", "[grow,fill,sg chart]16[grow,fill,sg chart]",
                "[grow,fill]"));
        charts.setOpaque(false);
        JPanel salesHeader = new JPanel(new MigLayout("insets 0, fillx, gapx 4", "", "[]"));
        salesHeader.setOpaque(false);
        salesHeader.add(revenueTitle, "growx, pushx, wmin 0");
        measures.values().forEach(salesHeader::add);
        charts.add(chartCard(salesHeader, revenue, revenueLegend), "grow, wmin 0");
        charts.add(chartCard(useTitle, use, useLegend), "grow, wmin 0");
        return charts;
    }

    /** A chart in a white card, with its title above and its legend under it. */
    private static JPanel chartCard(JComponent header, JComponent chart, JLabel legend) {
        JPanel card = new JPanel(new MigLayout("wrap 1, fill, insets 12, hidemode 3", "[grow,fill]",
                "[]8[220!,grow,fill]4[]"));
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createLineBorder(CARD_BORDER));
        chart.setOpaque(false);
        card.add(header, "growx");
        card.add(chart, "grow, hmin 0");
        card.add(legend, "growx, wmin 0");
        return card;
    }
}
