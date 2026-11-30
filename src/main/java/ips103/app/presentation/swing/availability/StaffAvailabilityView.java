package ips103.app.presentation.swing.availability;

import java.awt.Dimension;
import java.awt.event.KeyEvent;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Optional;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenuBar;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.KeyStroke;
import javax.swing.SpinnerDateModel;

import ips103.app.domain.value.TimeRange;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.swing.core.ViewMenu;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.availability.EmployeeAvailability;
import ips103.app.service.availability.FacilityAvailability;
import ips103.app.service.availability.TeamAvailability;
import net.miginfocom.swing.MigLayout;

/** Window where the administrator checks who is available in a time range. */
public final class StaffAvailabilityView extends JFrame {
    private static final long serialVersionUID = 1L;

    private final ViewMenu viewMenu;
    private final JLabel dayLabel = new JLabel();
    private final JSpinner day = new JSpinner(new SpinnerDateModel());
    private final JLabel fromLabel = new JLabel();
    private final JSpinner from = new JSpinner(new SpinnerDateModel());
    private final JLabel toLabel = new JLabel();
    private final JSpinner to = new JSpinner(new SpinnerDateModel());
    private final JButton show = new JButton();
    private final JLabel legend = new JLabel();
    private final JTabbedPane tabs = new JTabbedPane();
    private final AvailabilityTable byFacility = new AvailabilityTable();
    private final AvailabilityTable byTeam = new AvailabilityTable();
    private final JLabel selection = new JLabel();
    private final JButton details = new JButton();
    private final JButton close = new JButton();
    private List<FacilityAvailability> facilities = List.of();
    private List<TeamAvailability> teams = List.of();
    private Runnable showAction = () -> {
    };
    private Runnable detailsAction = () -> {
    };

    public StaffAvailabilityView(ViewChain chain) {
        viewMenu = new ViewMenu(chain);
        day.setEditor(new JSpinner.DateEditor(day, "dd/MM/yyyy"));
        from.setEditor(new JSpinner.DateEditor(from, "HH:mm"));
        to.setEditor(new JSpinner.DateEditor(to, "HH:mm"));
        dayLabel.setLabelFor(day);
        dayLabel.setDisplayedMnemonic(KeyEvent.VK_D);
        fromLabel.setLabelFor(from);
        fromLabel.setDisplayedMnemonic(KeyEvent.VK_R);
        toLabel.setLabelFor(to);
        toLabel.setDisplayedMnemonic(KeyEvent.VK_T);
        show.setMnemonic(KeyEvent.VK_S);
        details.setMnemonic(KeyEvent.VK_V);
        tabs.addTab("", new JScrollPane(byFacility));
        tabs.setMnemonicAt(0, KeyEvent.VK_F);
        tabs.addTab("", new JScrollPane(byTeam));
        tabs.setMnemonicAt(1, KeyEvent.VK_A);
        details.setEnabled(false);

        JPanel filters = new JPanel(new MigLayout("insets 0", "[][]16[][]8[][]16[]push[]", "[]"));
        filters.add(dayLabel);
        filters.add(day, "w 130!");
        filters.add(fromLabel);
        filters.add(from, "w 80!");
        filters.add(toLabel);
        filters.add(to, "w 80!");
        filters.add(show);
        filters.add(legend);

        JPanel buttons = new JPanel(new MigLayout("insets 0", "[grow][][]", "[]"));
        buttons.add(selection, "growx");
        buttons.add(details);
        buttons.add(close);

        JPanel content = new JPanel(
                new MigLayout("wrap 1, fill, insets 16 20 16 20", "[grow,fill]", "[]12[grow,fill]12[]"));
        content.add(filters);
        content.add(tabs, "grow");
        content.add(buttons);

        show.addActionListener(event -> showAction.run());
        details.addActionListener(event -> detailsAction.run());
        close.addActionListener(event -> dispose());
        byFacility.setOpenAction(() -> detailsAction.run());
        byTeam.setOpenAction(() -> detailsAction.run());
        byFacility.getSelectionModel().addListSelectionListener(event -> updateSelection());
        byTeam.getSelectionModel().addListSelectionListener(event -> updateSelection());
        tabs.addChangeListener(event -> updateSelection());
        getRootPane().setDefaultButton(show);
        getRootPane().registerKeyboardAction(event -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        JMenuBar bar = new JMenuBar();
        bar.add(viewMenu);
        setJMenuBar(bar);
        setContentPane(content);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        retranslate();
        setMinimumSize(new Dimension(960, 560));
        pack();
        setLocationRelativeTo(chain.current().orElse(null));
    }

    /** Applies the texts of the language in use. */
    public void retranslate() {
        setTitle(Messages.text("window.title.staffAvailability"));
        dayLabel.setText(Messages.text("availability.day"));
        fromLabel.setText(Messages.text("availability.from"));
        toLabel.setText(Messages.text("availability.to"));
        show.setText(Messages.text("availability.show"));
        legend.setText(Messages.text("availability.legend"));
        tabs.setTitleAt(0, Messages.text("availability.tab.facility"));
        tabs.setTitleAt(1, Messages.text("availability.tab.team"));
        details.setText(Messages.text("availability.details"));
        close.setText(Messages.text("availability.close"));
        byFacility.retranslate();
        showByFacility(facilities);
        byTeam.retranslate();
        showByTeam(teams);
        viewMenu.retranslate();
    }

    public void setShowAction(Runnable action) {
        showAction = action;
    }

    public void setDetailsAction(Runnable action) {
        detailsAction = action;
    }

    /** @return the day and time range chosen in the window. */
    public TimeRange range() {
        LocalDate date = toLocal((Date) day.getValue()).toLocalDate();
        return new TimeRange(date, hourOf(from), hourOf(to));
    }

    public void setRange(TimeRange range) {
        day.setValue(toDate(range.day().atStartOfDay()));
        from.setValue(toDate(range.day().atTime(range.from())));
        to.setValue(toDate(range.day().atTime(range.to())));
    }

    /** Fills the By facility tab: a heading per facility and its employees below. */
    public void showByFacility(List<FacilityAvailability> newFacilities) {
        facilities = newFacilities;
        List<AvailabilityTable.Row> rows = new ArrayList<>();
        for (FacilityAvailability facility : facilities) {
            String team = facility.teamName() == null ? Messages.text("availability.noTeam")
                    : Messages.format("availability.coveredBy", facility.teamName());
            rows.add(AvailabilityTable.Row.heading(facility.facility().getName() + "  \u00B7  " + team));
            facility.employees().forEach(employee -> rows.add(AvailabilityTable.Row.of(employee)));
        }
        byFacility.setRows(rows);
        updateSelection();
    }

    /** Fills the By team tab: a heading per team with its summary and its employees below. */
    public void showByTeam(List<TeamAvailability> newTeams) {
        teams = newTeams;
        List<AvailabilityTable.Row> rows = new ArrayList<>();
        for (TeamAvailability team : teams) {
            String covered = team.facilityNames().isEmpty() ? Messages.text("availability.noFacility")
                    : String.join(", ", team.facilityNames());
            rows.add(AvailabilityTable.Row.heading(team.team().getName() + "  \u00B7  "
                    + Messages.format("availability.working", team.workingCount(), team.employees().size())
                    + "  \u00B7  " + covered));
            team.employees().forEach(employee -> rows.add(AvailabilityTable.Row.of(employee)));
        }
        byTeam.setRows(rows);
        updateSelection();
    }

    /** @return the employee selected in the tab on view, empty if none. */
    public Optional<EmployeeAvailability> selectedEmployee() {
        return (tabs.getSelectedIndex() == 1 ? byTeam : byFacility).selectedEmployee();
    }

    public void showError(String message) {
        JOptionPane.showMessageDialog(this, message, getTitle(), JOptionPane.ERROR_MESSAGE);
    }

    private void updateSelection() {
        Optional<EmployeeAvailability> selected = selectedEmployee();
        details.setEnabled(selected.isPresent());
        selection.setText(selected
                .map(availability -> Messages.format("availability.selected",
                        availability.employee().getName() + " " + availability.employee().getSurname()))
                .orElse(""));
    }

    private static LocalTime hourOf(JSpinner spinner) {
        return toLocal((Date) spinner.getValue()).toLocalTime().withSecond(0).withNano(0);
    }

    private static LocalDateTime toLocal(Date date) {
        return LocalDateTime.ofInstant(date.toInstant(), ZoneId.systemDefault());
    }

    private static Date toDate(LocalDateTime moment) {
        return Date.from(moment.atZone(ZoneId.systemDefault()).toInstant());
    }
}