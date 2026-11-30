package ips103.app.presentation.swing.facilitymap;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.io.Serial;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.LongConsumer;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JMenuBar;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSplitPane;

import net.miginfocom.swing.MigLayout;

import ips103.app.domain.value.FacilityType;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.swing.core.ViewMenu;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.facilitymap.FacilityMapService.FacilityStatus;

/**
 * Window of the club map: the plan with every facility, its details and the
 * filters of the plan.
 */
public final class FacilityMapView extends JFrame {

    @Serial
    private static final long serialVersionUID = 1L;

    /** A filter of yes or no that can also be left out. */
    private enum TriState {
        ANY, YES, NO
    }

    private final FacilityMapViewModel model;
    private final FacilityMapCanvas canvas;
    private final FacilityDetailsPanel details;

    private final JLabel typeLabel = new JLabel();
    private final JLabel stateLabel = new JLabel();
    private final JLabel bookingsLabel = new JLabel();
    private final JComboBox<FacilityType> typeFilter = new JComboBox<>();
    private final JComboBox<TriState> stateFilter = new JComboBox<>(TriState.values());
    private final JComboBox<TriState> bookingsFilter = new JComboBox<>(TriState.values());
    private final JButton refresh = new JButton();
    private final JLabel titleLabel = new JLabel();
    private final JLabel subtitleLabel = new JLabel();
    private final JLabel openLabel = new JLabel();
    private final JLabel closedLabel = new JLabel();
    private final JLabel unstaffedLabel = new JLabel();
    private final JLabel hatchedLabel = new JLabel();
    private final JLabel faintLabel = new JLabel();
    private final JLabel ticketsLabel = new JLabel();
    private final ViewMenu viewMenu;

    private Consumer<FacilityMapCriteria> criteriaAction = criteria -> { };
    private Consumer<Optional<String>> chooseAction = code -> { };
    private final Map<FacilityAction, Consumer<FacilityStatus>> actions =
            new EnumMap<>(FacilityAction.class);

    /**
     * Builds the window of the map.
     *
     * @param chain chain of the windows of the application.
     * @param model state of the window.
     */
    public FacilityMapView(ViewChain chain, FacilityMapViewModel model) {
        assert chain != null && model != null : "the dependencies cannot be null";
        this.model = model;
        this.viewMenu = new ViewMenu(chain);
        this.canvas = new FacilityMapCanvas(model);
        this.details = new FacilityDetailsPanel(model);

        canvas.setChooseAction(code -> chooseAction.accept(Optional.ofNullable(code)));
        details.setActionHandler(action -> Optional.ofNullable(actions.get(action))
                .ifPresent(run -> model.chosenStatus().ifPresent(run)));

        typeFilter.addItem(null);
        for (FacilityType type : FacilityType.values())
            typeFilter.addItem(type);

        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        JMenuBar bar = new JMenuBar();
        bar.add(viewMenu);
        setJMenuBar(bar);
        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 20f));
        subtitleLabel.setForeground(new Color(0x6B6B66));
        openLabel.setIcon(new Swatch(Swatch.Kind.OPEN));
        closedLabel.setIcon(new Swatch(Swatch.Kind.CLOSED));
        unstaffedLabel.setIcon(new Swatch(Swatch.Kind.UNSTAFFED));
        hatchedLabel.setIcon(new Swatch(Swatch.Kind.HATCHED));
        faintLabel.setIcon(new Swatch(Swatch.Kind.FAINT));
        ticketsLabel.setIcon(new Swatch(Swatch.Kind.BADGE));
        for (JLabel label : new JLabel[] { openLabel, closedLabel, unstaffedLabel, hatchedLabel, faintLabel, ticketsLabel }) {
            label.setForeground(new Color(0x6B6B66));
            label.setIconTextGap(8);
        }
        setContentPane(content());
        wire();
        model.addListener(this::render);
        retranslate();
        setSize(1200, 800);
        setLocationRelativeTo(null);
    }

    private JPanel content() {
        JPanel toolbar = new JPanel(new MigLayout("insets 0", "[]6[]16[]6[]16[]6[]push[]", "[]"));
        toolbar.add(typeLabel);
        toolbar.add(typeFilter);
        toolbar.add(stateLabel);
        toolbar.add(stateFilter);
        toolbar.add(bookingsLabel);
        toolbar.add(bookingsFilter);
        toolbar.add(refresh);

        JPanel mapCard = new JPanel(new BorderLayout(0, 4));
        mapCard.setBorder(BorderFactory.createLineBorder(new Color(0xD4D2CA)));
        mapCard.add(canvas, BorderLayout.CENTER);
        JPanel legendRow = new JPanel(new MigLayout("insets 6 10 8 10, wrap 3", "[]24[]24[]", "[]4[]"));
        legendRow.add(openLabel);
        legendRow.add(closedLabel);
        legendRow.add(unstaffedLabel);
        legendRow.add(hatchedLabel);
        legendRow.add(faintLabel);
        legendRow.add(ticketsLabel);
        mapCard.add(legendRow, BorderLayout.SOUTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, mapCard, details);
        split.setResizeWeight(0.66);
        split.setBorder(null);

        JPanel panel = new JPanel(new MigLayout("wrap 1, fill, insets 16 20 12 20", "[grow,fill]",
                "[]2[]10[]8[grow,fill]"));
        panel.add(titleLabel);
        panel.add(subtitleLabel, "wmin 0");
        panel.add(toolbar, "growx");
        panel.add(split, "grow");
        return panel;
    }

    private void wire() {
        typeFilter.setRenderer((list, value, index, selected, focused) -> {
            JLabel label = new JLabel(value == null ? Messages.text("map.filter.any")
                    : Messages.text("facility.type." + value.name()));
            label.setOpaque(true);
            if (selected) {
                label.setBackground(list.getSelectionBackground());
                label.setForeground(list.getSelectionForeground());
            }
            return label;
        });
        stateFilter.setRenderer((list, value, index, selected, focused) -> {
            JLabel label = new JLabel(value == TriState.ANY ? Messages.text("map.filter.any")
                    : value == TriState.YES ? Messages.text("map.state.open") : Messages.text("map.state.closed"));
            label.setOpaque(true);
            if (selected) {
                label.setBackground(list.getSelectionBackground());
                label.setForeground(list.getSelectionForeground());
            }
            return label;
        });
        bookingsFilter.setRenderer((list, value, index, selected, focused) -> {
            JLabel label = new JLabel(value == TriState.ANY ? Messages.text("map.filter.any")
                    : value == TriState.YES ? Messages.text("map.details.bookableToday")
                            : Messages.text("map.details.notBookable"));
            label.setOpaque(true);
            if (selected) {
                label.setBackground(list.getSelectionBackground());
                label.setForeground(list.getSelectionForeground());
            }
            return label;
        });
        typeFilter.addActionListener(event -> criteriaAction.accept(criteria()));
        stateFilter.addActionListener(event -> criteriaAction.accept(criteria()));
        bookingsFilter.addActionListener(event -> criteriaAction.accept(criteria()));
        refresh.addActionListener(event -> render());
    }

    private FacilityMapCriteria criteria() {
        FacilityType type = (FacilityType) typeFilter.getSelectedItem();
        return new FacilityMapCriteria(Optional.ofNullable(type), asOptional((TriState) stateFilter.getSelectedItem()),
                asOptional((TriState) bookingsFilter.getSelectedItem()));
    }

    private static Optional<Boolean> asOptional(TriState state) {
        return state == null || state == TriState.ANY ? Optional.empty() : Optional.of(state == TriState.YES);
    }

    /** Shows the window, maximized. */
    public void openMaximized() {
        setVisible(true);
        setExtendedState(JFrame.MAXIMIZED_BOTH);
    }

    /** @param action what to do when the filters change. */
    public void setCriteriaAction(Consumer<FacilityMapCriteria> action) {
        assert action != null : "the action cannot be null";
        this.criteriaAction = action;
    }

    /** @param action what to do when a facility of the map is chosen. */
    public void setChooseAction(Consumer<Optional<String>> action) {
        assert action != null : "the action cannot be null";
        this.chooseAction = action;
    }

    /** @param action what to do when the map is read again. */
    public void setRefreshAction(Runnable action) {
        assert action != null : "the action cannot be null";
        refresh.addActionListener(event -> action.run());
    }

    /** @param action what to do when the employee opens the detail of a ticket. */
    public void setOpenTicketAction(LongConsumer action) {
        assert action != null : "the action cannot be null";
        details.setOpenTicket(action);
    }

    /**
     * Declares what an action of the details does.
     *
     * @param action the action.
     * @param run    what to do with the chosen facility.
     */
    public void setFacilityAction(FacilityAction action, Consumer<FacilityStatus> run) {
        assert action != null && run != null : "the action and what it does cannot be null";
        actions.put(action, run);
    }

    /** @param text the error, already translated. */
    public void showError(String text) {
        JOptionPane.showMessageDialog(this, text, getTitle(), JOptionPane.ERROR_MESSAGE);
    }

    /** Applies the language in use to every text of the window. */
    public void retranslate() {
        setTitle(Messages.text("map.title"));
        viewMenu.retranslate();
        titleLabel.setText(Messages.text("map.title"));
        subtitleLabel.setText(Messages.text("map.subtitle"));
        openLabel.setText(Messages.text("map.state.open"));
        closedLabel.setText(Messages.text("map.state.closed"));
        unstaffedLabel.setText(Messages.text("booking.timeline.unstaffed"));
        hatchedLabel.setText(Messages.text("map.legend.notBookable"));
        faintLabel.setText(Messages.text("map.legend.filteredOut"));
        ticketsLabel.setText(Messages.text("map.legend.tickets"));
        typeLabel.setText(Messages.text("map.filter.type"));
        stateLabel.setText(Messages.text("map.filter.state"));
        bookingsLabel.setText(Messages.text("map.filter.booking"));
        refresh.setText(Messages.text("button.refresh"));
        details.retranslate();
        render();
    }

    /** Repaints the window from the state of the model. */
    public void render() {
        canvas.repaint();
        details.render();
    }

    /** @return the model of the map, for the tests. */
    FacilityMapViewModel model() {
        return model;
    }

    /** The drawing of a mark of the map, as the legend shows it next to its text. */
    private static final class Swatch implements javax.swing.Icon {
        private static final int SIZE = 18;

        private enum Kind {
            OPEN, CLOSED, UNSTAFFED, HATCHED, FAINT, BADGE
        }

        private final Kind kind;

        private Swatch(Kind kind) {
            this.kind = kind;
        }

        @Override
        public void paintIcon(java.awt.Component c, java.awt.Graphics g, int x, int y) {
            java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
            try {
                g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                        java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                Color green = switch (kind) {
                    case CLOSED -> new Color(0xE65100);
                    case UNSTAFFED -> new Color(0x8D6E63);
                    default -> new Color(0x43A047);
                };
                if (kind == Kind.BADGE) {
                    g2.setColor(new Color(0xC62828));
                    g2.fillOval(x, y, SIZE, SIZE);
                    g2.setColor(Color.WHITE);
                    g2.setFont(c.getFont().deriveFont(Font.BOLD, 11f));
                    g2.drawString("1", x + 6, y + 13);
                    return;
                }
                g2.setColor(new Color(green.getRed(), green.getGreen(), green.getBlue(),
                        kind == Kind.FAINT ? 30 : 90));
                g2.fillRect(x, y, SIZE, SIZE);
                if (kind == Kind.HATCHED) {
                    g2.setClip(x, y, SIZE, SIZE);
                    g2.setColor(new Color(green.getRed(), green.getGreen(), green.getBlue(), 160));
                    for (int d = -SIZE; d < SIZE; d += 5)
                        g2.drawLine(x + d, y + SIZE, x + d + SIZE, y);
                    g2.setClip(null);
                }
                g2.setColor(new Color(green.getRed(), green.getGreen(), green.getBlue(),
                        kind == Kind.FAINT ? 90 : 255));
                g2.drawRect(x, y, SIZE - 1, SIZE - 1);
            } finally {
                g2.dispose();
            }
        }

        @Override
        public int getIconWidth() {
            return SIZE;
        }

        @Override
        public int getIconHeight() {
            return SIZE;
        }
    }
}
