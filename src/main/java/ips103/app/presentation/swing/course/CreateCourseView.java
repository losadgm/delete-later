package ips103.app.presentation.swing.course;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.event.KeyEvent;
import java.io.Serial;
import java.text.ParseException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JMenuBar;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SpinnerNumberModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import com.github.lgooddatepicker.components.DatePicker;

import ips103.app.domain.validation.booking.BookingPolicy;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.swing.core.ViewMenu;
import ips103.app.presentation.utils.i18n.Messages;
import net.miginfocom.swing.MigLayout;

/**
 * Administrator form that creates a course, with the weekly calendar of the
 * courses beside it. It opens over the whole screen.
 */
public final class CreateCourseView extends JDialog {
    @Serial
    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Color HINT = new Color(0x5F6368);
    private static final Color FITS = new Color(0x146C2E);
    private static final Color ERROR = new Color(0xB3261E);
    private static final int TEXT_WIDTH = 340;

    private final ViewMenu viewMenu;
    private final JLabel title = new JLabel();

    private final JLabel nameLabel = new JLabel();
    private final JLabel feeLabel = new JLabel();
    private final JLabel facilityLabel = new JLabel();
    private final JLabel coachLabel = new JLabel();
    private final JLabel startDateLabel = new JLabel();
    private final JLabel endDateLabel = new JLabel();
    private final JLabel daysLabel = new JLabel();
    private final JLabel sessionStartLabel = new JLabel();
    private final JLabel sessionHoursLabel = new JLabel();
    private final JLabel capacityLabel = new JLabel();
    private final JLabel quorumLabel = new JLabel();

    private final JTextField nameField = new JTextField(24);
    private final JSpinner feeField = new JSpinner(new SpinnerNumberModel(0.0, 0.0, 10000.0, 0.5));
    private final JComboBox<String> facilityField = new JComboBox<>();
    private final JComboBox<String> coachField = new JComboBox<>();
    private final JLabel coachHint = new JLabel();
    private final DatePicker startDateField = new DatePicker();
    private final DatePicker endDateField = new DatePicker();
    private final Map<DayOfWeek, JCheckBox> dayFields = new EnumMap<>(DayOfWeek.class);
    private final JComboBox<LocalTime> sessionStartField = new JComboBox<>();
    private final JComboBox<Integer> sessionHoursField = new JComboBox<>(new Integer[] { 1, 2 });
    private final JSpinner capacityField = new JSpinner(new SpinnerNumberModel(1, 1, 999, 1));
    private final JLabel freePlaces = new JLabel();
    private final JSpinner quorumField = new JSpinner(new SpinnerNumberModel(0, 0, 999, 1));

    private final JButton create = new JButton();
    private final JTextArea status = new JTextArea();
    private final JScrollPane statusScroll = new JScrollPane(status);

    private final JButton previousWeek = new JButton("<");
    private final JButton nextWeek = new JButton(">");
    private final JLabel weekTitle = new JLabel();
    private final JTextArea weekHint = new JTextArea(2, 1);
    private final CourseWeekPanel week = new CourseWeekPanel();
    private LocalDate shownMonday;

    /** Free places shown, {@code null} while they are unknown. */
    private Integer shownFree;
    private int shownCapacity;
    private boolean shownFits;
    /** Available coaches shown, {@code null} while they are unknown. */
    private Integer shownCoaches;

    private Supplier<String> lastError;
    private Runnable submitAction = () -> {
    };
    private Runnable formChangedAction = () -> {
    };
    private Runnable previousWeekAction = () -> {
    };
    private Runnable nextWeekAction = () -> {
    };

    /**
     * Creates a modal form owned by the current window.
     *
     * @param chain chain of views the window belongs to.
     */
    public CreateCourseView(ViewChain chain) {
        super(chain.current().orElse(null), ModalityType.APPLICATION_MODAL);
        viewMenu = new ViewMenu(chain);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 24f));
        weekTitle.setFont(weekTitle.getFont().deriveFont(Font.BOLD, 16f));
        freePlaces.setFont(freePlaces.getFont().deriveFont(Font.PLAIN, 12f));
        coachHint.setFont(coachHint.getFont().deriveFont(Font.PLAIN, 12f));
        coachField.setEnabled(false);

        feeField.setEditor(new JSpinner.NumberEditor(feeField, "0.00"));
        for (int hour = BookingPolicy.OPENS.getHour(); hour < BookingPolicy.CLOSES.getHour(); hour++)
            sessionStartField.addItem(LocalTime.of(hour, 0));
        sessionStartField.setSelectedIndex(-1);

        // Three days in each row, so the days do not make the form wider than its fields.
        JPanel days = new JPanel(new MigLayout("insets 0, wrap 3", "[]12[]12[]", ""));
        for (DayOfWeek day : DayOfWeek.values())
            if (BookingPolicy.OPEN_DAYS.contains(day)) {
                JCheckBox box = new JCheckBox();
                dayFields.put(day, box);
                days.add(box);
            }

        status.setForeground(ERROR);
        weekHint.setForeground(HINT);
        for (JTextArea text : new JTextArea[] { status, weekHint }) {
            text.setEditable(false);
            text.setFocusable(false);
            text.setLineWrap(true);
            text.setWrapStyleWord(true);
            text.setOpaque(false);
        }
        statusScroll.setBorder(null);
        statusScroll.setVisible(false);
        // A fixed size, so a long error does not widen the form.
        statusScroll.setPreferredSize(new Dimension(0, 120));

        JPanel form = new JPanel(new MigLayout("wrap 2, insets 0", "[right]12[360!]", ""));
        form.add(title, "span 2, align left, gapbottom 16");
        form.add(nameLabel);
        form.add(nameField, "growx");
        form.add(feeLabel);
        form.add(feeField, "growx");
        form.add(facilityLabel);
        form.add(facilityField, "growx");
        form.add(startDateLabel);
        form.add(startDateField, "growx");
        form.add(endDateLabel);
        form.add(endDateField, "growx");
        form.add(daysLabel, "aligny top, gaptop 4");
        form.add(days);
        form.add(sessionStartLabel);
        form.add(sessionStartField, "growx");
        form.add(sessionHoursLabel);
        form.add(sessionHoursField, "growx");
        // The coach goes after the time: the coaches offered depend on it.
        form.add(coachLabel);
        form.add(coachField, "growx");
        form.add(coachHint, "skip 1, growx, gapbottom 4");
        form.add(capacityLabel);
        form.add(capacityField, "growx");
        form.add(freePlaces, "skip 1, growx, gapbottom 4");
        form.add(quorumLabel);
        form.add(quorumField, "growx");
        form.add(statusScroll, "span 2, growx, hidemode 3, gaptop 12");
        form.add(create, "span 2, align center, growx 0, w 120!, h 36!, gaptop 12");

        JPanel weekHeader = new JPanel(new MigLayout("insets 0", "[]8[]16[grow]", ""));
        weekHeader.add(previousWeek);
        weekHeader.add(nextWeek);
        weekHeader.add(weekTitle);
        JPanel calendar = new JPanel(new MigLayout("fill, insets 0", "[grow,fill]", "[]4[]8[grow,fill]"));
        calendar.add(weekHeader, "wrap");
        // A small width to start with: the text wraps to whatever the calendar leaves it.
        calendar.add(weekHint, "growx, w 100:100, wrap");
        calendar.add(week, "grow");

        JPanel content = new JPanel(new MigLayout("fill, insets 24", "[]32[grow,fill]", "[grow,fill]"));
        content.add(form, "aligny top, growx 0");
        content.add(calendar, "grow");

        create.addActionListener(event -> submitAction.run());
        previousWeek.addActionListener(event -> previousWeekAction.run());
        nextWeek.addActionListener(event -> nextWeekAction.run());
        listenToTheForm();

        getRootPane().setDefaultButton(create);
        JMenuBar bar = new JMenuBar();
        bar.add(viewMenu);
        setJMenuBar(bar);
        setContentPane(content);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        getRootPane().registerKeyboardAction(event -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        retranslate();
        setMinimumSize(new Dimension(1100, 700));
        pack();
        // A dialog cannot be maximized: it takes the whole screen but the task bar.
        setBounds(GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds());
    }

    /** Applies the texts of the language in use. */
    public void retranslate() {
        setTitle(Messages.text("window.title.createCourse"));
        title.setText(Messages.text("course.new.title"));
        nameLabel.setText(Messages.text("course.new.name"));
        feeLabel.setText(Messages.text("course.new.fee"));
        facilityLabel.setText(Messages.text("course.new.facility"));
        coachLabel.setText(Messages.text("course.new.coach"));
        startDateLabel.setText(Messages.text("course.new.startDate"));
        endDateLabel.setText(Messages.text("course.new.endDate"));
        daysLabel.setText(Messages.text("course.new.days"));
        sessionStartLabel.setText(Messages.text("course.new.sessionStart"));
        sessionHoursLabel.setText(Messages.text("course.new.sessionHours"));
        capacityLabel.setText(Messages.text("course.new.capacity"));
        quorumLabel.setText(Messages.text("course.new.quorum"));
        dayFields.forEach((day, box) -> box.setText(dayName(day)));
        create.setText(Messages.text("course.new.create"));
        weekHint.setText(Messages.text("course.week.hint"));
        if (shownMonday != null)
            weekTitle.setText(Messages.format("course.week.title", shownMonday.format(DATE)));
        paintFreePlaces();
        paintCoachHint();
        if (lastError != null)
            showError(lastError);
        viewMenu.retranslate();
        week.repaint();
        revalidate();
        repaint();
    }

    /**
     * Shows the facilities to choose from, none chosen.
     *
     * @param labels text of each facility, in the order of their ids.
     */
    public void setFacilities(List<String> labels) {
        facilityField.removeAllItems();
        labels.forEach(facilityField::addItem);
        facilityField.setSelectedIndex(-1);
    }

    /**
     * Shows the coaches to choose from. The list can only be used when it has
     * some coach.
     *
     * @param labels   text of each coach, in the order of their ids.
     * @param selected position of the coach to keep chosen, -1 for none.
     */
    public void setCoaches(List<String> labels, int selected) {
        coachField.removeAllItems();
        labels.forEach(coachField::addItem);
        coachField.setSelectedIndex(selected < labels.size() ? selected : -1);
        coachField.setEnabled(!labels.isEmpty());
    }

    /**
     * Tells below the coach how many coaches are available.
     *
     * @param count how many coaches are available.
     */
    public void showCoachesFound(int count) {
        shownCoaches = count;
        paintCoachHint();
    }

    /** Tells below the coach what is missing to find the available coaches. */
    public void showCoachesUnknown() {
        shownCoaches = null;
        paintCoachHint();
    }

    /** @param action what the Create button does. */
    public void setSubmitAction(Runnable action) {
        submitAction = action;
    }

    /** @param action what to do when any field of the form changes. */
    public void setFormChangedAction(Runnable action) {
        formChangedAction = action;
    }

    /** @param action what the button of the previous week does. */
    public void setPreviousWeekAction(Runnable action) {
        previousWeekAction = action;
    }

    /** @param action what the button of the next week does. */
    public void setNextWeekAction(Runnable action) {
        nextWeekAction = action;
    }

    /**
     * Shows the courses of a week in the calendar.
     *
     * @param monday  first day of the week.
     * @param entries the courses that run some day of it.
     */
    public void showWeek(LocalDate monday, List<CourseWeekPanel.Entry> entries) {
        shownMonday = monday;
        weekTitle.setText(Messages.format("course.week.title", monday.format(DATE)));
        week.showWeek(monday, entries);
    }

    /**
     * Shows in the calendar the course of the form.
     *
     * @param preview the course of the form, {@code null} to show none.
     */
    public void showPreview(CourseWeekPanel.Entry preview) {
        week.showPreview(preview);
    }

    /**
     * Shows below the capacity how many places the facility has left at the time
     * of the sessions.
     *
     * @param free     places left.
     * @param capacity capacity of the facility.
     * @param fits     whether the capacity written fits in them.
     */
    public void showFreePlaces(int free, int capacity, boolean fits) {
        shownFree = free;
        shownCapacity = capacity;
        shownFits = fits;
        paintFreePlaces();
    }

    /** Tells below the capacity what is missing to count the free places. */
    public void showFreePlacesUnknown() {
        shownFree = null;
        paintFreePlaces();
    }

    /** @return the name written, as it is. */
    public String courseName() {
        return nameField.getText();
    }

    /** @return the monthly fee written, in cents. */
    public long feeCents() {
        commit(feeField);
        return Math.round(((Number) feeField.getValue()).doubleValue() * 100);
    }

    /** @return the position of the chosen facility, -1 if none. */
    public int facilityIndex() {
        return facilityField.getSelectedIndex();
    }

    /** @return the position of the chosen coach, -1 if none. */
    public int coachIndex() {
        return coachField.getSelectedIndex();
    }

    /** @return the first day chosen, {@code null} if none. */
    public LocalDate startDate() {
        return startDateField.getDate();
    }

    /** @return the last day chosen, {@code null} if none. */
    public LocalDate endDate() {
        return endDateField.getDate();
    }

    /** @return the days of the week ticked. */
    public Set<DayOfWeek> chosenDays() {
        Set<DayOfWeek> chosen = EnumSet.noneOf(DayOfWeek.class);
        dayFields.forEach((day, box) -> {
            if (box.isSelected())
                chosen.add(day);
        });
        return chosen;
    }

    /** @return when the sessions start, {@code null} if not chosen. */
    public LocalTime sessionStart() {
        return (LocalTime) sessionStartField.getSelectedItem();
    }

    /** @return how many hours every session lasts. */
    public int sessionHours() {
        return (Integer) sessionHoursField.getSelectedItem();
    }

    /** @return the capacity written. */
    public int capacity() {
        commit(capacityField);
        return ((Number) capacityField.getValue()).intValue();
    }

    /** @return the quorum written. */
    public int quorum() {
        commit(quorumField);
        return ((Number) quorumField.getValue()).intValue();
    }

    /**
     * Shows, below the form, the rules the course breaks.
     *
     * @param error error of the use case.
     */
    public void showError(Supplier<String> error) {
        lastError = error;
        status.setText(error.get());
        status.setCaretPosition(0);
        statusScroll.setVisible(true);
        revalidate();
        repaint();
    }

    /**
     * Tells that the data of the form could not be loaded.
     *
     * @param error error of the use case.
     */
    public void showLoadError(String error) {
        JOptionPane.showMessageDialog(getOwner(), error, getTitle(), JOptionPane.ERROR_MESSAGE);
    }

    /**
     * Tells that the course was created.
     *
     * @param courseName name of the created course.
     */
    public void showCreated(String courseName) {
        JOptionPane.showMessageDialog(this, Messages.format("course.new.created", courseName), getTitle(),
                JOptionPane.INFORMATION_MESSAGE);
    }

    /** Writes the free places in the language in use. */
    private void paintFreePlaces() {
        if (shownFree == null) {
            freePlaces.setForeground(HINT);
            freePlaces.setText(wrapped(Messages.text("course.new.freePlaces.unknown")));
        } else {
            freePlaces.setForeground(shownFits ? FITS : ERROR);
            freePlaces.setText(wrapped(Messages.format("course.new.freePlaces", String.valueOf(shownFree),
                    String.valueOf(shownCapacity))));
        }
    }

    /** Writes how many coaches are available in the language in use. */
    private void paintCoachHint() {
        if (shownCoaches == null) {
            coachHint.setForeground(HINT);
            coachHint.setText(wrapped(Messages.text("course.new.coaches.unknown")));
        } else if (shownCoaches == 0) {
            coachHint.setForeground(ERROR);
            coachHint.setText(wrapped(Messages.text("course.new.coaches.none")));
        } else {
            coachHint.setForeground(HINT);
            coachHint.setText(wrapped(Messages.format("course.new.coaches.found", String.valueOf(shownCoaches))));
        }
    }

    /** A text that wraps to the width of the fields. */
    private static String wrapped(String text) {
        return "<html><body style='width:" + TEXT_WIDTH + "px'>" + text + "</body></html>";
    }

    /** Tells the controller every time a field of the form changes. */
    private void listenToTheForm() {
        nameField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                formChangedAction.run();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                formChangedAction.run();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                formChangedAction.run();
            }
        });
        facilityField.addActionListener(event -> formChangedAction.run());
        coachField.addActionListener(event -> formChangedAction.run());
        sessionStartField.addActionListener(event -> formChangedAction.run());
        sessionHoursField.addActionListener(event -> formChangedAction.run());
        startDateField.addDateChangeListener(event -> formChangedAction.run());
        endDateField.addDateChangeListener(event -> formChangedAction.run());
        capacityField.addChangeListener(event -> formChangedAction.run());
        dayFields.values().forEach(box -> box.addActionListener(event -> formChangedAction.run()));
    }

    /** Takes what is written in a spinner even if the person did not press Enter. */
    private static void commit(JSpinner spinner) {
        try {
            spinner.commitEdit();
        } catch (ParseException notANumber) {
            // The spinner keeps its last valid value.
        }
    }

    private static String dayName(DayOfWeek day) {
        String name = day.getDisplayName(TextStyle.FULL, Messages.locale());
        return name.substring(0, 1).toUpperCase(Messages.locale()) + name.substring(1);
    }
}
