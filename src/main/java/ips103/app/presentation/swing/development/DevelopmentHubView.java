package ips103.app.presentation.swing.development;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Font;
import java.awt.Window;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenuBar;
import javax.swing.JPanel;

import com.github.lgooddatepicker.components.DatePicker;
import com.github.lgooddatepicker.components.TimePicker;

import ips103.app.DemoScenario;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.swing.core.ViewMenu;
import ips103.app.presentation.utils.i18n.Messages;
import net.miginfocom.swing.MigLayout;

/**
 * Window of the development hub: it launches one of the features of the
 * application, so they can be tested without going through the whole
 * application.
 */
public class DevelopmentHubView extends JFrame {
    private static final long serialVersionUID = 1L;
    private static final Color MESSAGE = new Color(0x5F6368);
    private static final Color ERROR = new Color(0xB3261E);
    /** Height of the combo and of the launch button. */
    static final int CONTROL_HEIGHT = 32;
    /** Width of the combo that chooses the feature to launch. */
    private static final int FEATURE_WIDTH = 240;

    private final JLabel titleLabel = new JLabel();
    private final JLabel subtitleLabel = new JLabel();
    private final JLabel featureLabel = new JLabel();
    private final JLabel viewLabel = new JLabel();
    private final JComboBox<DevelopmentFeature> featureCombo = new JComboBox<>();
    private final JButton launchButton = new JButton();
    private final JCheckBox clockSpoofCheckBox = new JCheckBox();
    private final JLabel clockTitleLabel = new JLabel();
    private final JLabel clockDateLabel = new JLabel();
    private final JLabel clockTimeLabel = new JLabel();
    private final DatePicker clockDatePicker = new DatePicker();
    private final TimePicker clockTimePicker = new TimePicker();
    private final JCheckBox clockFreezeCheckBox = new JCheckBox();
    private final JButton clockResetButton = new JButton();
    private final JPanel clockPanel;
    private final JLabel databaseTitleLabel = new JLabel();
    private final JButton databaseCreateButton = new JButton();
    private final JButton databaseDataButton = new JButton();
    private final JButton databaseDemoButton = new JButton();
    /** The scenario the demo is loaded in: how far the work teams cover the club. */
    private final JComboBox<DemoScenario> scenarioCombo = new JComboBox<>(DemoScenario.values());
    private final JLabel databaseMessageLabel = new JLabel();
    private final JPanel databasePanel;
    private final UserPickerView userPicker = new UserPickerView();
    private final ViewMenu viewMenu;

    private Runnable launchAction = () -> {
    };
    private Runnable clockApplyAction = () -> {
    };
    private Runnable clockResetAction = () -> {
    };
    private Runnable clockSpoofAction = () -> {
    };
    private Runnable databaseCreateAction = () -> {
    };
    private Runnable databaseDataAction = () -> {
    };
    private Consumer<DemoScenario> databaseDemoAction = scenario -> {
    };
    private boolean updatingClock;
    private boolean databaseCreated;
    private boolean sessionStarted;
    private boolean blocked;

    /**
     * Creates the window of the development hub.
     *
     * @param chain chain of views the window belongs to.
     */
    public DevelopmentHubView(ViewChain chain) {
        assert chain != null : "the chain cannot be null";
        this.viewMenu = new ViewMenu(chain);
        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 20f));
        subtitleLabel.setForeground(MESSAGE);
        featureCombo.setRenderer(new FeatureRenderer());
        launchButton.addActionListener(event -> launchAction.run());
        clockSpoofCheckBox.addActionListener(event -> enableTheClockSection());
        clockDatePicker.setDateToToday();
        clockTimePicker.setTimeToNow();
        clockDatePicker.addDateChangeListener(event -> onClockChange());
        clockTimePicker.addTimeChangeListener(event -> onClockChange());
        clockFreezeCheckBox.addActionListener(event -> clockApplyAction.run());
        clockResetButton.addActionListener(event -> clockResetAction.run());
        databaseCreateButton.addActionListener(event -> databaseCreateAction.run());
        databaseDataButton.addActionListener(event -> databaseDataAction.run());
        databaseDemoButton.addActionListener(event -> databaseDemoAction
                .accept((DemoScenario) scenarioCombo.getSelectedItem()));
        scenarioCombo.setSelectedItem(DemoScenario.STAFFED);
        scenarioCombo.addActionListener(event -> describeScenario());
        scenarioCombo.setRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                    boolean selected, boolean focused) {
                super.getListCellRendererComponent(list, value, index, selected, focused);
                if (value instanceof DemoScenario scenario)
                    setText(Messages.text("demo.scenario." + scenario.name()));
                return this;
            }
        });
        this.clockPanel = clockSection();
        this.databasePanel = databaseSection();
        databaseMessageLabel.setForeground(MESSAGE);
        enableTheClockSection();
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setJMenuBar(menuBar());
        setContentPane(content());
        retranslate();
        applyEnabledState();
        setLocationRelativeTo(null);
    }

    /** Applies the texts of the language in use. */
    public void retranslate() {
        setTitle(Messages.text("window.title.development"));
        viewMenu.retranslate();
        titleLabel.setText(Messages.text("window.title.development"));
        subtitleLabel.setText(Messages.text("hub.subtitle"));
        featureLabel.setText(Messages.text("hub.feature"));
        viewLabel.setText(Messages.text("hub.view"));
        launchButton.setText(Messages.text("hub.launch"));
        clockSpoofCheckBox.setText(Messages.text("hub.clock.spoof"));
        clockTitleLabel.setText(Messages.text("hub.clock.title"));
        clockDateLabel.setText(Messages.text("hub.clock.date"));
        clockTimeLabel.setText(Messages.text("hub.clock.time"));
        clockFreezeCheckBox.setText(Messages.text("hub.clock.freeze"));
        clockResetButton.setText(Messages.text("hub.clock.reset"));
        databaseTitleLabel.setText(Messages.text("hub.database.title"));
        databaseCreateButton.setText(Messages.text("hub.database.create"));
        databaseDataButton.setText(Messages.text("hub.database.data"));
        databaseDemoButton.setText(Messages.text("hub.database.demo"));
        describeScenario();
        scenarioCombo.repaint();
        userPicker.retranslate();
        featureCombo.repaint();
        pack();
        repaint();
    }

    /** @return the field that chooses the user of the session. */
    public UserPickerView userPicker() {
        return userPicker;
    }

    /**
     * Replaces the features that can be launched.
     *
     * @param features features available to the user of the session.
     */
    public void setFeatures(List<DevelopmentFeature> features) {
        assert features != null : "the features cannot be null";

        featureCombo.setModel(new DefaultComboBoxModel<>(features.toArray(DevelopmentFeature[]::new)));
        applyEnabledState();
    }

    /**
     * Tells the window whether the schema of the database is in place: the data
     * can only be loaded over it, and nothing else works without it.
     *
     * @param created whether the schema of the database exists.
     */
    public void setDatabaseCreated(boolean created) {
        this.databaseCreated = created;
        applyEnabledState();
    }

    /**
     * Tells the window whether a user started a session.
     *
     * @param started whether there is a user in the session.
     */
    public void setSessionStarted(boolean started) {
        this.sessionStarted = started;
        applyEnabledState();
    }

    /** Clears the message of the database section. */
    public void clearDatabaseMessage() {
        databaseMessageLabel.setForeground(MESSAGE);
        databaseMessageLabel.setText("");
    }

    /**
     * Shows an error of the database section.
     *
     * @param message text of the error.
     */
    public void showDatabaseError(String message) {
        assert message != null : "the message cannot be null";

        databaseMessageLabel.setForeground(ERROR);
        databaseMessageLabel.setText(message);
    }

    /** @return the feature chosen in the window, empty when there is none. */
    public Optional<DevelopmentFeature> selectedFeature() {
        return Optional.ofNullable((DevelopmentFeature) featureCombo.getSelectedItem());
    }

    /** Blocks the window, so it cannot be used while another one is open. */
    public void block() {
        blocked = true;
        viewMenu.setEnabled(false);
        applyEnabledState();
    }

    /**
     * Unblocks the window, which keeps the rules of the database and the session.
     */
    public void unblock() {
        blocked = false;
        viewMenu.setEnabled(true);
        applyEnabledState();
    }

    /**
     * Applies the rules of the window: the data of the database can only be
     * loaded over its schema, and a feature can only be launched from a session
     * over a database that is in place. The labels are never greyed out, they
     * name their section.
     */
    private void applyEnabledState() {
        boolean usable = !blocked;
        boolean ready = usable && databaseCreated;
        boolean launchable = ready && sessionStarted && featureCombo.getItemCount() > 0;
        databaseCreateButton.setEnabled(usable);
        databaseDataButton.setEnabled(ready);
        databaseDemoButton.setEnabled(ready);
        scenarioCombo.setEnabled(ready);
        userPicker.setEnabled(ready);
        featureCombo.setEnabled(ready && sessionStarted);
        launchButton.setEnabled(launchable);
    }

    /**
     * Blocks the window until another one is closed.
     *
     * @param child window that takes the control while it is open.
     */
    public void blockUntilClosed(Window child) {
        assert child != null : "the window cannot be null";

        block();
        child.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent event) {
                unblock();
            }
        });
    }

    /**
     * Sets the action of the launch button.
     *
     * @param launchAction action that opens the chosen feature.
     */
    public void setLaunchAction(Runnable launchAction) {
        assert launchAction != null : "the action cannot be null";
        this.launchAction = launchAction;
    }

    /**
     * Sets the action that applies the clock section to the application clock.
     *
     * @param clockApplyAction action that reads the fields and updates the clock.
     */
    public void setClockApplyAction(Runnable clockApplyAction) {
        assert clockApplyAction != null : "the action cannot be null";
        this.clockApplyAction = clockApplyAction;
    }

    /**
     * Sets the action that resets the clock section to the system time.
     *
     * @param clockResetAction action that resets the fields and the clock.
     */
    public void setClockResetAction(Runnable clockResetAction) {
        assert clockResetAction != null : "the action cannot be null";
        this.clockResetAction = clockResetAction;
    }

    /**
     * Sets the action that creates the schema of the database.
     *
     * @param databaseCreateAction action that creates the tables and empties them.
     */
    public void setDatabaseCreateAction(Runnable databaseCreateAction) {
        assert databaseCreateAction != null : "the action cannot be null";
        this.databaseCreateAction = databaseCreateAction;
    }

    /**
     * Sets the action that loads the sample data of the database.
     *
     * @param databaseDataAction action that loads the sample rows.
     */
    public void setDatabaseDataAction(Runnable databaseDataAction) {
        assert databaseDataAction != null : "the action cannot be null";
        this.databaseDataAction = databaseDataAction;
    }

    /**
     * Sets the action that loads the demo data of the database.
     *
     * @param databaseDemoAction action that loads the demo rows in the scenario chosen.
     */
    public void setDatabaseDemoAction(Consumer<DemoScenario> databaseDemoAction) {
        assert databaseDemoAction != null : "the action cannot be null";
        this.databaseDemoAction = databaseDemoAction;
    }

    /**
     * Sets the action run when the clock of the application is spoofed or left
     * alone.
     *
     * @param clockSpoofAction action that applies or clears the clock.
     */
    public void setClockSpoofAction(Runnable clockSpoofAction) {
        assert clockSpoofAction != null : "the action cannot be null";
        this.clockSpoofAction = clockSpoofAction;
    }

    /**
     * @return whether the clock section can change the clock of the application.
     */
    public boolean isClockSpoofed() {
        return clockSpoofCheckBox.isSelected();
    }

    /** @return the date chosen in the clock section, empty when there is none. */
    public LocalDate clockDate() {
        return clockDatePicker.getDate();
    }

    /** @return the time chosen in the clock section, empty when there is none. */
    public LocalTime clockTime() {
        return clockTimePicker.getTime();
    }

    /** @return whether the clock must be frozen at the chosen date and time. */
    public boolean isClockFrozen() {
        return clockFreezeCheckBox.isSelected();
    }

    /** Puts the fields of the clock section back to the system date and time. */
    public void setClockToSystemTime() {
        updatingClock = true;
        clockDatePicker.setDateToToday();
        clockTimePicker.setTimeToNow();
        clockFreezeCheckBox.setSelected(false);
        updatingClock = false;
    }

    private void onClockChange() {
        if (!updatingClock)
            clockApplyAction.run();
    }

    /**
     * Greys the clock section out, and tells the controller about the change: the
     * clock is only changed when it is spoofed. The title of the section and the
     * check box keep working: one names the section, the other spoofs it back.
     */
    private void enableTheClockSection() {
        setEnabled(clockSpoofCheckBox.isSelected(), clockPanel, clockSpoofCheckBox, clockTitleLabel);
        clockSpoofAction.run();
    }

    /**
     * Enables or disables a component and all its children, leaving out the given
     * components.
     */
    private static void setEnabled(boolean enabled, Component component, Component... excluded) {
        if (List.of(excluded).contains(component))
            return;
        component.setEnabled(enabled);
        if (component instanceof Container container)
            for (Component child : container.getComponents())
                setEnabled(enabled, child, excluded);
    }

    private JMenuBar menuBar() {
        JMenuBar bar = new JMenuBar();
        bar.add(viewMenu);
        return bar;
    }

    private JPanel content() {
        JPanel content = new JPanel(
                new MigLayout("wrap 1, fillx, insets 20", "[grow,fill]", "[]6[]24[]24[]24[]24[]6[]"));
        content.add(titleLabel, "growx");
        content.add(subtitleLabel, "growx");
        content.add(clockPanel, "growx");
        content.add(databasePanel, "growx");
        content.add(userPicker, "growx");
        content.add(featureLabel, "growx");
        content.add(featureRow(), "growx");
        return content;
    }

    private JPanel featureRow() {
        JPanel row = new JPanel(new MigLayout("insets 0", "[]8[]8[]", "[]"));
        row.add(viewLabel);
        row.add(featureCombo, "wmin " + FEATURE_WIDTH + ", h " + CONTROL_HEIGHT + "!");
        row.add(launchButton, "h " + CONTROL_HEIGHT + "!");
        return row;
    }

    private JPanel databaseSection() {
        JPanel section = new JPanel(new MigLayout("wrap 1, insets 0", "[grow,fill]", "[]8[]"));
        section.add(databaseTitleRow(), "growx");
        section.add(databaseButtons(), "growx");
        return section;
    }

    /**
     * The title of the section with its message on the side: a message of its own
     * row would either leave a hole while it is empty or push the sections below
     * it out of the window when it appears.
     */
    private JPanel databaseTitleRow() {
        JPanel row = new JPanel(new MigLayout("insets 0", "[]12[grow,fill]", "[]"));
        row.add(databaseTitleLabel);
        row.add(databaseMessageLabel, "growx");
        return row;
    }

    /** Says in the tooltip of the scenario what it is for. */
    private void describeScenario() {
        if (scenarioCombo.getSelectedItem() instanceof DemoScenario scenario)
            scenarioCombo.setToolTipText(Messages.text("demo.scenario.hint." + scenario.name()));
    }

    private JPanel databaseButtons() {
        JPanel row = new JPanel(new MigLayout("insets 0", "[]8[]8[]4[]", "[]"));
        row.add(databaseCreateButton, "h " + CONTROL_HEIGHT + "!");
        row.add(databaseDataButton, "h " + CONTROL_HEIGHT + "!");
        row.add(scenarioCombo, "h " + CONTROL_HEIGHT + "!");
        row.add(databaseDemoButton, "h " + CONTROL_HEIGHT + "!");
        return row;
    }

    private JPanel clockSection() {
        JPanel section = new JPanel(new MigLayout("wrap 4, insets 0", "[]8[grow]12[]8[grow]", "[]8[]"));
        section.add(clockTitleLabel, "span 4, growx, wrap");
        section.add(clockSpoofCheckBox, "span 4, growx, wrap");
        section.add(clockDateLabel);
        section.add(clockDatePicker, "growx");
        section.add(clockTimeLabel);
        section.add(clockTimePicker, "growx, wrap");
        section.add(clockFreezeCheckBox, "span 2");
        section.add(clockResetButton, "span 2, align right");
        return section;
    }

    /** @return the check box that spoofs the clock, to be used by the tests. */
    JCheckBox clockSpoofCheckBox() {
        return clockSpoofCheckBox;
    }

    /** @return the date picker of the clock, to be used by the tests. */
    DatePicker clockDatePicker() {
        return clockDatePicker;
    }

    /** @return the time picker of the clock, to be used by the tests. */
    TimePicker clockTimePicker() {
        return clockTimePicker;
    }

    /** @return the panel of the clock section, to be used by the tests. */
    JPanel clockPanel() {
        return clockPanel;
    }

    /** @return the panel of the database section, to be used by the tests. */
    JPanel databasePanel() {
        return databasePanel;
    }

    /** @return the button that creates the database, to be used by the tests. */
    JButton databaseCreateButton() {
        return databaseCreateButton;
    }

    /** @return the button that loads the sample data, to be used by the tests. */
    JButton databaseDataButton() {
        return databaseDataButton;
    }

    /** @return the button that loads the demo data, to be used by the tests. */
    JButton databaseDemoButton() {
        return databaseDemoButton;
    }

    /** @return the message of the database section, to be used by the tests. */
    JLabel databaseMessageLabel() {
        return databaseMessageLabel;
    }

    /** Draws the name of the feature in the language in use. */
    private static final class FeatureRenderer extends DefaultListCellRenderer {
        private static final long serialVersionUID = 1L;

        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected,
                boolean focused) {
            super.getListCellRendererComponent(list, value, index, selected, focused);
            if (value instanceof DevelopmentFeature feature)
                setText(feature.text());
            return this;
        }
    }
}
