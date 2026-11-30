package ips103.app.presentation.swing.booking;

import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenuBar;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.border.Border;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

import com.github.lgooddatepicker.components.DatePicker;

import ips103.app.domain.entity.Facility;
import ips103.app.domain.validation.booking.BookingPolicy;
import ips103.app.domain.validation.booking.Stretch;
import ips103.app.domain.value.BookingCriteria;
import ips103.app.domain.value.BookingKind;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.swing.core.ViewMenu;
import ips103.app.presentation.utils.i18n.FacilityNames;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.presentation.utils.i18n.PersonNames;
import ips103.app.service.booking.BookingService.Attendee;
import ips103.app.service.booking.BookingService.BookingSummary;
import ips103.app.service.booking.BookingService.FacilityDay;
import ips103.app.service.booking.BookingService.HourSlot;
import ips103.app.service.booking.BookingService.Reason;
import net.miginfocom.swing.MigLayout;

/**
 * Window where a member books a facility, alone or with a group, sees which
 * facilities they can book on a day and when, and goes through their bookings. It
 * paints the model and tells what the member does; its controller talks to the
 * use cases.
 */
public final class BookingView extends JFrame {
    private static final long serialVersionUID = 1L;

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM);
    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:mm");
    private static final int FORM_WIDTH = 400;
    private static final int ROW_HEIGHT = 34;
    /** A facility of the table takes two lines: its name and its capacity. */
    private static final int HOUR_ROW_HEIGHT = 46;
    private static final int NAME_COLUMN_WIDTH = 150;
    /** The slot the form proposes when it opens and after each booking. */
    private static final LocalTime DEFAULT_START = LocalTime.of(10, 0);

    // The palette of the window: a tint and an ink for each kind of note or hour.
    private static final Color CARD = Color.WHITE;
    private static final Color CARD_BORDER = new Color(0xD4D2CA);
    private static final Color MUTED = new Color(0x6B6B66);
    private static final Color ACCENT = new Color(0x2F6FDE);
    static final Tone NEUTRAL = new Tone(new Color(0xE9E8E4), new Color(0x5C5B57));
    static final Tone INFO = new Tone(new Color(0xDCE8FB), new Color(0x1F55B8));
    static final Tone SUCCESS = new Tone(new Color(0xDCEFDC), new Color(0x2E6B2E));
    static final Tone WARNING = new Tone(new Color(0xF8E6CC), new Color(0x8A5A12));
    static final Tone ERROR = new Tone(new Color(0xF6D7D3), new Color(0x9B2C22));
    static final Tone HIGHLIGHT = new Tone(new Color(0xE6DEF7), new Color(0x5A3EA6));

    /**
     * A tint and its ink, for a note, a chip or an hour of the table.
     *
     * @param tint the background.
     * @param ink  the text.
     */
    record Tone(Color tint, Color ink) {
    }

    private final transient BookingViewModel model;
    private final transient Clock clock;
    private final ViewMenu viewMenu;

    private final JLabel titleLabel = new JLabel();
    private final JLabel balanceLabel = new JLabel();
    private final JLabel subtitleLabel = new JLabel();

    // The form.
    private final JLabel formTitle = new JLabel();
    private final JLabel facilityLabel = new JLabel();
    private final JComboBox<Facility> facilityCombo = new JComboBox<>();
    private final JLabel dayLabel = new JLabel();
    private final DatePicker dayPicker = new DatePicker();
    private final JLabel hoursLabel = new JLabel();
    private final JPanel slotsPanel = new JPanel(new MigLayout("insets 0, wrap 1, gap 0 4", "[grow,fill]"));
    private final List<SlotRow> slotRows = new ArrayList<>();
    private final JButton addSlotButton = new JButton();
    private final JLabel hoursCountLabel = new JLabel();
    private final JLabel selectionNote = note();
    private final JRadioButton individualButton = new JRadioButton();
    private final JRadioButton groupButton = new JRadioButton();
    private final JLabel kindHint = note();
    private final JLabel attendeesLabel = new JLabel();
    private final JTextField attendeeSearch = new JTextField();
    private final JComboBox<String> memberCombo = new JComboBox<>();
    private final JButton addAttendeeButton = new JButton();
    private final DefaultListModel<String> chosen = new DefaultListModel<>();
    private final JList<String> chosenList = new JList<>(chosen);
    private final JButton removeAttendeeButton = new JButton();
    private final JLabel aloneLabel = new JLabel();
    private final CardLayout attendeesCards = new CardLayout();
    private final JPanel attendeesHolder = new JPanel(attendeesCards);
    private final JLabel rulesLabel = new JLabel();
    private final JButton stopEditingButton = new JButton();
    private final JButton bookButton = new JButton();

    // The availability of a day.
    private final JLabel availabilityTitle = new JLabel();
    private final JButton previousDay = new JButton("<");
    private final JLabel availabilityDay = new JLabel("", SwingConstants.CENTER);
    private final JButton nextDay = new JButton(">");
    private final JButton refreshAvailabilityButton = new JButton();
    private final AvailabilityModel availabilityModel = new AvailabilityModel();
    private final JTable availabilityTable = new JTable(availabilityModel);
    private final JScrollPane availabilityScroll = new JScrollPane(availabilityTable);
    private final JPanel legend = new JPanel(new MigLayout("insets 0, nogrid, gap 8 6", "", ""));

    // The bookings of the member.
    private final JLabel bookingsTitle = new JLabel();
    private final JLabel kindFilterLabel = new JLabel();
    private final JComboBox<String> kindFilter = new JComboBox<>();
    private final JLabel stateFilterLabel = new JLabel();
    private final JComboBox<String> stateFilter = new JComboBox<>();
    private final JLabel sortLabel = new JLabel();
    private final JComboBox<String> sortChoice = new JComboBox<>();
    private final JLabel directionLabel = new JLabel();
    private final JComboBox<String> directionChoice = new JComboBox<>();
    private final JButton refreshBookingsButton = new JButton();
    private final BookingsModel bookingsModel = new BookingsModel();
    private final JTable bookingsTable = new JTable(bookingsModel);
    private final JLabel emptyBookings = new JLabel("", SwingConstants.CENTER);
    private final CardLayout bookingsCards = new CardLayout();
    private final JPanel bookingsHolder = new JPanel(bookingsCards);
    private final JButton detailsButton = new JButton();
    private final JButton changeAttendeesButton = new JButton();
    private final JButton cancelButton = new JButton();
    private final JLabel countLabel = new JLabel();
    private final JButton previousPage = new JButton();
    private final JLabel pageLabel = new JLabel();
    private final JButton nextPage = new JButton();
    private final JButton closeButton = new JButton();

    /** The day the table shows, which may be another than the day of the form. */
    private LocalDate tableDay;
    private BookingKind kind = BookingKind.INDIVIDUAL;
    private Optional<BookingSummary> editing = Optional.empty();
    /** Set while the window fills its own fields, so filling them is not a choice. */
    private boolean writing;

    private transient Runnable bookAction = () -> {
    };
    private transient Runnable dayChange = () -> {
    };
    private transient Runnable attendeesChange = () -> {
    };
    private transient Consumer<BookingCriteria> criteriaAction = criteria -> {
    };
    private transient IntConsumer pageAction = page -> {
    };
    private transient Optional<Consumer<BookingSummary>> cancelAction = Optional.empty();
    private transient Optional<Consumer<BookingSummary>> changeAttendeesAction = Optional.empty();
    private transient Optional<Consumer<BookingSummary>> saveAttendeesAction = Optional.empty();

    /**
     * Creates the window.
     *
     * @param chain chain of views the window belongs to.
     * @param model state of the window, of the member it was opened for.
     * @param clock clock that tells the current day.
     */
    public BookingView(ViewChain chain, BookingViewModel model, Clock clock) {
        assert chain != null && model != null && clock != null : "the dependencies cannot be null";
        this.model = model;
        this.clock = clock;
        this.viewMenu = new ViewMenu(chain);
        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 20f));
        balanceLabel.setFont(balanceLabel.getFont().deriveFont(Font.BOLD));
        balanceLabel.setForeground(INFO.ink());
        subtitleLabel.setForeground(MUTED);
        for (JLabel section : List.of(formTitle, availabilityTitle, bookingsTitle))
            section.setFont(section.getFont().deriveFont(Font.BOLD, 15f));
        availabilityDay.setFont(availabilityDay.getFont().deriveFont(Font.BOLD));
        rulesLabel.setForeground(ERROR.ink());
        aloneLabel.setForeground(MUTED);
        hoursCountLabel.setForeground(MUTED);
        emptyBookings.setForeground(MUTED);

        facilityCombo.setRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected,
                    boolean focused) {
                super.getListCellRendererComponent(list, value, index, selected, focused);
                setText(value instanceof Facility facility ? nameWithCapacity(facility)
                        : Messages.text("form.choose"));
                return this;
            }
        });
        ButtonGroup kinds = new ButtonGroup();
        kinds.add(individualButton);
        kinds.add(groupButton);
        individualButton.setSelected(true);
        chosenList.setVisibleRowCount(4);
        var attendeeRenderer = new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;
            @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                    boolean selected, boolean focused) {
                String text = value instanceof String label
                        ? model.attendeeBalanceText(label, facility().map(Facility::getId)) : "";
                return super.getListCellRendererComponent(list, text, index, selected, focused);
            }
        };
        memberCombo.setRenderer(attendeeRenderer);
        chosenList.setCellRenderer(attendeeRenderer);

        dayPicker.setDate(LocalDate.now(clock).plusDays(1));
        tableDay = dayPicker.getDate();
        setSlots(List.of(new Stretch(tableDay.atTime(DEFAULT_START), tableDay.atTime(DEFAULT_START.plusHours(1)))));
        setupAvailabilityTable();
        setupBookingsTable();
        wire();

        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setJMenuBar(menuBar());
        setContentPane(content());
        retranslate();
        setSize(1400, 900);
        setLocationRelativeTo(null);
    }

    // ------------------------------------------------------------------ layout

    private JMenuBar menuBar() {
        JMenuBar bar = new JMenuBar();
        bar.add(viewMenu);
        return bar;
    }

    private JPanel content() {
        JPanel content = new JPanel(new MigLayout("wrap 1, fill, insets 16 20 12 20", "[grow,fill]",
                "[]12[grow,fill]8[]"));
        content.add(header(), "growx");
        JPanel right = new JPanel(new MigLayout("wrap 1, fill, insets 0", "[grow,fill]", "[]8[]12[]8[grow,fill]"));
        right.add(availabilityTitle);
        right.add(card(availabilityPanel()), "growx");
        right.add(bookingsTitle);
        right.add(card(bookingsPanel()), "grow, hmin 0");
        JPanel left = new JPanel(new MigLayout("wrap 1, fill, insets 0", "[grow,fill]", "[]8[grow,fill]"));
        left.add(formTitle);
        left.add(card(formPanel()), "grow");
        JPanel columns = new JPanel(new MigLayout("insets 0, fill", "[" + FORM_WIDTH + "!]16[grow,fill]",
                "[grow,fill]"));
        columns.add(left, "grow");
        columns.add(right, "grow, wmin 0");
        content.add(columns, "grow, hmin 0");
        JPanel actions = new JPanel(new MigLayout("insets 0, fillx", "push[]", "[]"));
        actions.add(closeButton);
        content.add(actions, "growx");
        return content;
    }

    private JPanel header() {
        JPanel heading = new JPanel(new MigLayout("insets 0", "[]12[]", "[]"));
        heading.add(titleLabel);
        heading.add(chip(balanceLabel, INFO));
        JPanel header = new JPanel(new MigLayout("wrap 1, insets 0, fillx", "[grow,fill]", "[]2[]"));
        header.add(heading);
        header.add(subtitleLabel);
        return header;
    }

    /** A card: a white panel with the border of the other windows of the club. */
    private static JPanel card(JPanel content) {
        JPanel card = new JPanel(new MigLayout("fill, insets 12", "[grow,fill]", "[grow,fill]"));
        card.setBackground(CARD);
        content.setOpaque(false);
        card.setBorder(BorderFactory.createLineBorder(CARD_BORDER));
        card.add(content, "grow");
        return card;
    }

    private JPanel formPanel() {
        JPanel kinds = new JPanel(new MigLayout("insets 0", "[]12[]", "[]"));
        kinds.setOpaque(false);
        individualButton.setOpaque(false);
        groupButton.setOpaque(false);
        kinds.add(individualButton);
        kinds.add(groupButton);

        JPanel hours = new JPanel(new MigLayout("insets 0, fillx", "[]push[]", "[]"));
        hours.setOpaque(false);
        hours.add(addSlotButton);
        hours.add(hoursCountLabel);
        slotsPanel.setOpaque(false);

        attendeesHolder.setOpaque(false);
        attendeesHolder.add(groupAttendees(), BookingKind.GROUP.name());
        JPanel alone = new JPanel(new MigLayout("insets 0, fillx", "[grow,fill]", "[]"));
        alone.setOpaque(false);
        alone.add(aloneLabel, "wmin 0");
        attendeesHolder.add(alone, BookingKind.INDIVIDUAL.name());

        JPanel buttons = new JPanel(new MigLayout("insets 0, fillx", "push[][]", "[]"));
        buttons.setOpaque(false);
        buttons.add(stopEditingButton, "hidemode 3");
        buttons.add(bookButton);

        JPanel form = new JPanel(new MigLayout("wrap 1, fillx, insets 0", "[grow,fill]",
                "[]2[]8[]2[]8[]2[]4[]8[]12[]6[]8[]2[grow,fill]8[]8[]"));
        form.add(facilityLabel);
        form.add(facilityCombo, "growx");
        form.add(dayLabel);
        form.add(dayPicker, "growx");
        form.add(hoursLabel);
        form.add(slotsPanel, "growx");
        form.add(hours, "growx");
        form.add(selectionNote, "growx, wmin 0");
        form.add(kinds);
        form.add(kindHint, "growx, wmin 0");
        form.add(attendeesLabel);
        form.add(attendeesHolder, "grow, wmin 0");
        form.add(rulesLabel, "growx, wmin 0, hidemode 3");
        form.add(buttons, "growx");
        return form;
    }

    private JPanel groupAttendees() {
        JPanel panel = new JPanel(new MigLayout("wrap 2, fillx, insets 0", "[grow,fill][]", "[]4[]6[grow,fill][]"));
        panel.setOpaque(false);
        panel.add(attendeeSearch, "span 2, growx");
        panel.add(memberCombo, "growx, wmin 0");
        panel.add(addAttendeeButton);
        panel.add(new JScrollPane(chosenList), "span 2, grow, hmin 60");
        panel.add(removeAttendeeButton, "span 2, alignx right");
        return panel;
    }

    private JPanel availabilityPanel() {
        JPanel head = new JPanel(new MigLayout("insets 0, fillx", "[]4[140!]4[]push[]", "[]"));
        head.setOpaque(false);
        head.add(previousDay);
        head.add(availabilityDay, "growx");
        head.add(nextDay);
        head.add(refreshAvailabilityButton);
        legend.setOpaque(false);
        JScrollPane scroll = availabilityScroll;
        scroll.getViewport().setBackground(CARD);
        JPanel panel = new JPanel(new MigLayout("wrap 1, fillx, insets 0", "[grow,fill]", "[]8[]8[]"));
        panel.add(head, "growx");
        panel.add(scroll, "growx");
        panel.add(legend, "growx, wmin 0");
        return panel;
    }

    private JPanel bookingsPanel() {
        JPanel filters = new JPanel(new MigLayout("insets 0, fillx", "[160!]8[160!]16[160!]8[130!]16:push[]",
                "[]2[]"));
        filters.setOpaque(false);
        filters.add(kindFilterLabel, "cell 0 0");
        filters.add(kindFilter, "cell 0 1, growx");
        filters.add(stateFilterLabel, "cell 1 0");
        filters.add(stateFilter, "cell 1 1, growx");
        filters.add(sortLabel, "cell 2 0");
        filters.add(sortChoice, "cell 2 1, growx");
        filters.add(directionLabel, "cell 3 0");
        filters.add(directionChoice, "cell 3 1, growx");
        filters.add(refreshBookingsButton, "cell 4 1");

        JScrollPane scroll = new JScrollPane(bookingsTable);
        scroll.getViewport().setBackground(CARD);
        bookingsHolder.setOpaque(false);
        bookingsHolder.add(scroll, "list");
        bookingsHolder.add(emptyBookings, "empty");

        JPanel actions = new JPanel(new MigLayout("insets 0, fillx", "[]8[]8[]push[]16[]8[]8[]", "[]"));
        actions.setOpaque(false);
        actions.add(detailsButton);
        actions.add(changeAttendeesButton, "hidemode 3");
        actions.add(cancelButton, "hidemode 3");
        actions.add(countLabel);
        actions.add(previousPage);
        actions.add(pageLabel);
        actions.add(nextPage);

        JPanel panel = new JPanel(new MigLayout("wrap 1, fill, insets 0", "[grow,fill]", "[]8[grow,fill]8[]"));
        panel.add(filters, "growx");
        panel.add(bookingsHolder, "grow, hmin 120");
        panel.add(actions, "growx");
        return panel;
    }

    /** A label painted as a note: its tint, its ink and some air around the text. */
    private static JLabel note() {
        JLabel note = new JLabel();
        note.setOpaque(true);
        note.setVerticalAlignment(SwingConstants.TOP);
        return note;
    }

    private static void tone(JLabel note, Tone tone) {
        note.setBackground(tone.tint());
        note.setForeground(tone.ink());
        note.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(tone.tint().darker()),
                BorderFactory.createEmptyBorder(6, 8, 6, 8)));
    }

    private static JLabel chip(JLabel label, Tone tone) {
        label.setOpaque(true);
        label.setBackground(tone.tint());
        label.setForeground(tone.ink());
        label.setBorder(BorderFactory.createEmptyBorder(2, 8, 2, 8));
        return label;
    }

    // ------------------------------------------------------------------ wiring

    private void wire() {
        facilityCombo.addActionListener(event -> followForm());
        dayPicker.addDateChangeListener(event -> {
            if (!writing)
                dayChanged();
        });
        addSlotButton.addActionListener(event -> addSlot());
        individualButton.addActionListener(event -> chooseKind(BookingKind.INDIVIDUAL));
        groupButton.addActionListener(event -> chooseKind(BookingKind.GROUP));
        attendeeSearch.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                fillMembers();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                fillMembers();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                fillMembers();
            }
        });
        addAttendeeButton.addActionListener(event -> addAttendee());
        removeAttendeeButton.addActionListener(event -> removeAttendee());
        bookButton.addActionListener(event -> editing.ifPresentOrElse(
                booking -> saveAttendeesAction.ifPresent(save -> save.accept(booking)), bookAction));
        stopEditingButton.addActionListener(event -> stopEditing());
        previousDay.addActionListener(event -> shiftDay(-1));
        nextDay.addActionListener(event -> shiftDay(1));
        for (JComboBox<String> filter : List.of(kindFilter, stateFilter, sortChoice, directionChoice))
            filter.addActionListener(event -> {
                if (!writing)
                    criteriaAction.accept(criteria());
            });
        previousPage.addActionListener(event -> pageAction.accept(model.pageNumber() - 1));
        nextPage.addActionListener(event -> pageAction.accept(model.pageNumber() + 1));
        bookingsTable.getSelectionModel().addListSelectionListener(event -> enableBookingActions());
        bookingsTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                if (event.getClickCount() == 2)
                    selectedBooking().ifPresent(BookingView.this::showDetails);
            }
        });
        detailsButton.addActionListener(event -> selectedBooking().ifPresent(this::showDetails));
        changeAttendeesButton.addActionListener(event -> selectedBooking()
                .ifPresent(booking -> changeAttendeesAction.ifPresent(action -> action.accept(booking))));
        cancelButton.addActionListener(event -> selectedBooking()
                .ifPresent(booking -> cancelAction.ifPresent(action -> action.accept(booking))));
        closeButton.addActionListener(event -> dispose());
    }

    /** @param action what to do when the member asks to book. */
    public void setBookAction(Runnable action) {
        assert action != null : "the action cannot be null";
        this.bookAction = action;
    }

    /** @param action what to do when the day of the table changes. */
    public void setDayChangeAction(Runnable action) {
        assert action != null : "the action cannot be null";
        this.dayChange = action;
    }

    /** @param action what to do when the kind or the attendees change. */
    public void setAttendeesChangeAction(Runnable action) {
        assert action != null : "the action cannot be null";
        this.attendeesChange = action;
    }

    /** @param action what to do when the filters or the sort change. */
    public void setCriteriaAction(Consumer<BookingCriteria> action) {
        assert action != null : "the action cannot be null";
        this.criteriaAction = action;
    }

    /** @param action what to do when the member asks for another page. */
    public void setPageAction(IntConsumer action) {
        assert action != null : "the action cannot be null";
        this.pageAction = action;
    }

    /** @param action what to do when the member asks to read the table again. */
    public void setAvailabilityRefreshAction(Runnable action) {
        assert action != null : "the action cannot be null";
        refreshAvailabilityButton.addActionListener(event -> action.run());
    }

    /** @param action what to do when the member asks to read the list of bookings again. */
    public void setBookingsRefreshAction(Runnable action) {
        assert action != null : "the action cannot be null";
        refreshBookingsButton.addActionListener(event -> action.run());
    }

    /** @param action what to do to cancel a booking: offered only when it is set. */
    public void setCancelAction(Consumer<BookingSummary> action) {
        this.cancelAction = Optional.of(action);
        enableBookingActions();
    }

    /** @param action what to do to change who attends a booking: offered only when it is set. */
    public void setChangeAttendeesAction(Consumer<BookingSummary> action) {
        this.changeAttendeesAction = Optional.of(action);
        enableBookingActions();
    }

    /** @param action what to do to save the attendees of the booking being changed. */
    public void setSaveAttendeesAction(Consumer<BookingSummary> action) {
        this.saveAttendeesAction = Optional.of(action);
    }

    /** Shows the window, maximized, as the other full windows of the application. */
    public void openMaximized() {
        setVisible(true);
        setExtendedState(JFrame.MAXIMIZED_BOTH);
    }

    // ------------------------------------------------------------------ the form

    /** @return the facility chosen, if any. */
    public Optional<Facility> facility() {
        return Optional.ofNullable((Facility) facilityCombo.getSelectedItem());
    }

    /** @return the day the table shows. */
    public LocalDate day() {
        return tableDay;
    }

    /** @return the day of the form, or {@code null} when none is chosen. */
    public LocalDate formDay() {
        return dayPicker.getDate();
    }

    /** @return the slots of the form, or none while one of them is incomplete. */
    public List<Stretch> slots() {
        LocalDate day = formDay();
        if (day == null)
            return List.of();
        List<Stretch> slots = new ArrayList<>();
        for (SlotRow row : slotRows) {
            Optional<Stretch> slot = row.slotOn(day);
            if (slot.isEmpty())
                return List.of();
            slots.add(slot.get());
        }
        return slots;
    }

    /** @return the kind of booking chosen. */
    public BookingKind kind() {
        return kind;
    }

    /** @return the labels of the other members chosen for a group. */
    public List<String> chosenAttendees() {
        return kind == BookingKind.GROUP ? IntStream.range(0, chosen.size()).mapToObj(chosen::get).toList()
                : List.of();
    }

    /**
     * Puts in the form the other members of a group.
     *
     * @param labels the labels of the members.
     */
    public void setChosenAttendees(List<String> labels) {
        chosen.clear();
        labels.forEach(chosen::addElement);
        fillMembers();
        followForm();
    }

    /** @return the booking whose attendees are being changed, if any. */
    public Optional<BookingSummary> editing() {
        return editing;
    }

    /**
     * Fills the form with a facility, a day and an hour, as another window proposes
     * them. A facility that is not listed is left unchosen.
     *
     * @param facilityId the facility.
     * @param day        the day.
     * @param start      the start of the hour, on the hour.
     */
    public void preselect(long facilityId, LocalDate day, LocalTime start) {
        assert day != null && start != null : "the day and the hour are needed";
        model.facilities().stream().filter(facility -> facility.getId() == facilityId).findFirst()
                .ifPresent(facilityCombo::setSelectedItem);
        setSlots(List.of(new Stretch(day.atTime(start), day.atTime(start.plusHours(1)))));
        writing = true;
        try {
            dayPicker.setDate(day);
        } finally {
            writing = false;
        }
        dayChanged();
    }

    /** Leaves the form as it opens: no facility, tomorrow, from ten to eleven, alone. */
    public void clearForm() {
        clearRules();
        writing = true;
        try {
            facilityCombo.setSelectedIndex(-1);
            dayPicker.setDate(LocalDate.now(clock).plusDays(1));
        } finally {
            writing = false;
        }
        LocalDate day = formDay();
        setSlots(List.of(new Stretch(day.atTime(DEFAULT_START), day.atTime(DEFAULT_START.plusHours(1)))));
        chosen.clear();
        chooseKind(BookingKind.INDIVIDUAL);
        followForm();
    }

    /**
     * Shows the rules a booking breaks, one per line.
     *
     * @param messages the rules, in words.
     */
    public void showRules(List<String> messages) {
        rulesLabel.setText(html(String.join("<br>", messages.stream().map(BookingView::escape).toList())));
        rulesLabel.setVisible(true);
        revalidate();
    }

    /** Hides the rules the form showed. */
    public void clearRules() {
        rulesLabel.setText("");
        rulesLabel.setVisible(false);
    }

    /**
     * Shows an error over the window.
     *
     * @param text what went wrong.
     */
    public void showError(String text) {
        JOptionPane.showMessageDialog(this, text, getTitle(), JOptionPane.ERROR_MESSAGE);
    }

    private void chooseKind(BookingKind chosenKind) {
        if (editing.isPresent() && chosenKind != BookingKind.GROUP)
            return;
        boolean changed = kind != chosenKind;
        kind = chosenKind;
        individualButton.setSelected(chosenKind == BookingKind.INDIVIDUAL);
        groupButton.setSelected(chosenKind == BookingKind.GROUP);
        kindHint.setText(html(Messages.text("booking.kind.hint." + chosenKind.name())));
        tone(kindHint, WARNING);
        attendeesCards.show(attendeesHolder, chosenKind.name());
        if (changed)
            attendeesChange.run();
        followForm();
    }

    private void dayChanged() {
        if (formDay() == null) {
            followForm();
            return;
        }
        tableDay = formDay();
        availabilityDay.setText(DAY.format(tableDay));
        dayChange.run();
        followForm();
    }

    private void shiftDay(int days) {
        tableDay = tableDay.plusDays(days);
        availabilityDay.setText(DAY.format(tableDay));
        dayChange.run();
    }

    private void addSlot() {
        List<Stretch> slots = slots();
        if (slots.isEmpty() || hoursOf(slots) >= BookingPolicy.MAXIMUM_HOURS)
            return;
        Stretch last = slots.get(slots.size() - 1);
        // The new slot starts an hour after the last one, so the two stay apart.
        LocalDateTime start = last.end().plusHours(1);
        if (start.toLocalTime().isBefore(BookingPolicy.CLOSES) && !start.toLocalTime().equals(LocalTime.MIDNIGHT)) {
            List<Stretch> more = new ArrayList<>(slots);
            more.add(new Stretch(start, start.plusHours(1)));
            setSlots(more);
        }
        followForm();
    }

    private void removeSlot(SlotRow row) {
        if (slotRows.size() <= 1)
            return;
        slotRows.remove(row);
        slotsPanel.remove(row.panel);
        slotsPanel.revalidate();
        followForm();
    }

    /** Puts some slots in the form, one row each. */
    private void setSlots(List<Stretch> slots) {
        slotRows.clear();
        slotsPanel.removeAll();
        for (Stretch slot : slots) {
            SlotRow row = new SlotRow();
            row.show(slot);
            slotRows.add(row);
            slotsPanel.add(row.panel, "growx");
        }
        slotsPanel.revalidate();
        slotsPanel.repaint();
    }

    private static long hoursOf(List<Stretch> slots) {
        return slots.stream().mapToLong(slot -> java.time.Duration.between(slot.start(), slot.end()).toHours())
                .sum();
    }

    /**
     * The form changed: the table marks what it holds, the note says whether it can
     * be booked and the button follows.
     */
    private void followForm() {
        if (writing)
            return;
        balanceLabel.setText(model.balanceText(facility().map(Facility::getId)));
        memberCombo.repaint();
        chosenList.repaint();
        List<Stretch> slots = slots();
        hoursCountLabel.setText(Messages.format("booking.hours.count", hoursOf(slots), BookingPolicy.MAXIMUM_HOURS));
        addSlotButton.setEnabled(editing.isEmpty() && !slots.isEmpty()
                && hoursOf(slots) < BookingPolicy.MAXIMUM_HOURS);
        availabilityTable.repaint();
        renderSelection();
    }

    /** Writes the note of the form: what is chosen, or why it cannot be booked. */
    private void renderSelection() {
        Optional<Facility> picked = facility();
        List<Stretch> slots = slots();
        if (picked.isEmpty() || slots.isEmpty()) {
            selectionNote.setText(html(escape(Messages.text("booking.selection.none"))));
            tone(selectionNote, INFO);
            bookButton.setEnabled(false);
            return;
        }
        String facility = FacilityNames.of(picked.get().getName());
        String day = DAY.format(slots.get(0).start());
        if (!BookingPolicy.STAFFED.holds(picked.get())) {
            showNote(WARNING, "booking.selection.unstaffed.title",
                    Messages.format("booking.selection.unstaffed", facility));
            bookButton.setEnabled(false);
            return;
        }
        List<String> problems = bookingProblems();
        if (!problems.isEmpty()) {
            showNote(ERROR, "booking.selection.blocked.title", Messages.format("booking.selection.blocked", facility,
                    day, SlotTexts.of(slots), String.join(". ", problems)));
            bookButton.setEnabled(false);
            return;
        }
        bookButton.setEnabled(true);
        if (editing.isPresent()) {
            showNote(WARNING, "booking.edit.selection.title",
                    Messages.format("booking.edit.selection", facility, day, SlotTexts.of(slots)));
            return;
        }
        showNote(SUCCESS, "booking.selection.title",
                Messages.format("booking.selection.picked", facility, day, slotsWithRoom(picked.get(), slots)));
    }

    private void showNote(Tone tone, String titleKey, String text) {
        selectionNote.setText(html("<b>" + escape(Messages.text(titleKey)) + "</b> " + escape(text)));
        tone(selectionNote, tone);
    }

    /** @return why what the form holds cannot be booked, in words; empty when it can. */
    private List<String> bookingProblems() {
        Optional<Facility> picked = facility();
        List<Stretch> slots = slots();
        if (picked.isEmpty() || slots.isEmpty())
            return List.of();
        return model.problemsWith(picked.get().getId(), slots).stream().map(this::describe).distinct().toList();
    }

    /**
     * The slots as the note of an individual booking tells them: each one with the
     * places it has left in its busiest hour. A group has it to itself, so its slots
     * say only their time.
     */
    private String slotsWithRoom(Facility facility, List<Stretch> slots) {
        if (kind == BookingKind.GROUP || facility.knownCapacity().isEmpty())
            return SlotTexts.of(slots);
        return slots.stream().map(slot -> {
            String text = SlotTexts.of(slot);
            return model.dayOf(facility.getId(), slot.start().toLocalDate())
                    .flatMap(day -> BookingPolicy.hoursOf(slot).stream()
                            .map(hour -> day.hourAt(hour).flatMap(day::placesLeft)).flatMap(Optional::stream)
                            .min(Long::compare))
                    .map(left -> Messages.format("booking.selection.placesLeft", text, left)).orElse(text);
        }).collect(Collectors.joining(", "));
    }

    /** A reason in words, after the name of the attendee it is about, if any. */
    private String describe(Reason reason) {
        return reason.attendee().map(id -> model.nameOf(id) + ": ").orElse("")
                + Messages.text("validation." + reason.code());
    }

    private static String nameWithCapacity(Facility facility) {
        String name = FacilityNames.of(facility.getName());
        if (!BookingPolicy.STAFFED.holds(facility))
            return Messages.format("booking.facility.unstaffed", name);
        return facility.knownCapacity().map(capacity -> Messages.format("booking.facility.capacity", name, capacity))
                .orElse(name);
    }

    private void fillMembers() {
        String search = attendeeSearch.getText().strip().toLowerCase();
        DefaultComboBoxModel<String> items = new DefaultComboBoxModel<>();
        model.otherMembers().stream().filter(label -> !chosen.contains(label))
                .filter(label -> search.isEmpty() || label.toLowerCase().contains(search))
                .forEach(items::addElement);
        memberCombo.setModel(items);
        addAttendeeButton.setEnabled(items.getSize() > 0);
    }

    private void addAttendee() {
        if (memberCombo.getSelectedItem() instanceof String label && !chosen.contains(label)) {
            chosen.addElement(label);
            attendeeSearch.setText("");
            fillMembers();
            attendeesChange.run();
            followForm();
        }
    }

    private void removeAttendee() {
        List<String> picked = chosenList.getSelectedValuesList();
        if (picked.isEmpty())
            return;
        picked.forEach(chosen::removeElement);
        fillMembers();
        attendeesChange.run();
        followForm();
    }

    // ------------------------------------------------------------------ confirmations

    /**
     * Asks whether to make a booking, saying what it costs: the use each attendee
     * spends and the uses they will have left.
     *
     * @param facility the facility.
     * @param slots    its slots.
     * @return the other attendees to book with, or empty when the member does not
     *         confirm.
     */
    public Optional<List<String>> confirmBook(Facility facility, List<Stretch> slots) {
        List<String> lines = new ArrayList<>();
        lines.add(FacilityNames.of(facility.getName()) + " - " + DAY.format(slots.get(0).start()) + ", "
                + SlotTexts.of(slots));
        lines.add(Messages.text("booking.confirm.kind." + kind.name()));
        lines.add(Messages.format("booking.confirm.facilityUses", FacilityNames.of(facility.getName())));
        lines.add("");
        lines.add(Messages.text("booking.confirm.attendees." + kind.name()) + ":");
        lines.add("  " + Messages.format("booking.confirm.uses", model.labelOf(model.memberId()),
                Math.max(0, model.usesLeft(facility.getId()) - 1)));
        for (String label : chosenAttendees())
            lines.add("  " + Messages.format("booking.confirm.uses", label,
                    Math.max(0, model.usesOfLabel(label, facility.getId()).orElse(0) - 1)));
        lines.add("");
        lines.add(Messages.text("booking.confirm.notice"));
        return confirm(text(lines), Messages.text("booking.book.title"), Messages.text("booking.book"))
                ? Optional.of(chosenAttendees())
                : Optional.empty();
    }

    /**
     * Asks whether to cancel a booking.
     *
     * @param booking the booking.
     * @return whether the member confirms.
     */
    public boolean confirmCancel(BookingSummary booking) {
        return confirm(Messages.format("booking.cancel.message", describe(booking)),
                Messages.text("booking.cancel.title"), Messages.text("booking.cancel.title"));
    }

    /**
     * Asks whether to save who attends a booking: who joins and who leaves, and the
     * uses it costs or gives back.
     *
     * @param booking   the booking.
     * @param attendees who will attend.
     * @return whether the member confirms.
     */
    public boolean confirmAttendees(BookingSummary booking, List<Long> attendees) {
        List<String> lines = new ArrayList<>();
        lines.add(describe(booking));
        lines.add(Messages.format("booking.confirm.facilityUses", model.facilityName(booking.facilityId())));
        lines.add("");
        lines.add(Messages.text("booking.edit.confirm.joining") + ":");
        attendees.stream().filter(id -> !booking.attendeeIds().contains(id)).forEach(id -> lines.add("  "
                + Messages.format("booking.confirm.uses", model.labelOf(id),
                        Math.max(0, model.usesOf(id, booking.facilityId()).orElse(0) - 1))));
        lines.add(Messages.text("booking.edit.confirm.leaving") + ":");
        booking.attendees().stream().filter(attendee -> !attendees.contains(attendee.memberId()))
                .forEach(attendee -> lines.add("  " + Messages.format("booking.confirm.uses", attendee.label(),
                        model.usesOf(attendee.memberId(), booking.facilityId()).orElse(0) + 1)));
        lines.add("");
        lines.add(Messages.text("booking.edit.confirm.notice"));
        return confirm(text(lines), Messages.text("booking.edit.title"), Messages.text("booking.edit.save"));
    }

    /** Asks with the texts of the application, not the ones of the system language. */
    private boolean confirm(Object body, String title, String yes) {
        Object[] options = { yes, Messages.text("button.cancel") };
        return JOptionPane.showOptionDialog(this, body, title, JOptionPane.DEFAULT_OPTION,
                JOptionPane.QUESTION_MESSAGE, null, options, options[0]) == 0;
    }

    /** Shows a booking and everyone who attends it, read only. */
    private void showDetails(BookingSummary booking) {
        List<String> lines = new ArrayList<>();
        lines.add(describe(booking));
        lines.add(Messages.text("booking.kind." + booking.kind().name()) + " - " + stateText(booking));
        lines.add("");
        lines.add(Messages.format("booking.details.attendees", booking.attendees().size()));
        for (var attendee : booking.attendees()) {
            String marks = attendee.memberId() == booking.booker().memberId()
                    ? " - " + Messages.text("booking.details.booker")
                    : "";
            String you = attendee.memberId() == model.memberId() ? " - " + Messages.text("booking.details.you") : "";
            lines.add("  " + shown(attendee) + marks + you);
        }
        JOptionPane.showMessageDialog(this, text(lines), Messages.text("booking.details.title"),
                JOptionPane.INFORMATION_MESSAGE);
    }

    /** A text area that reads as the body of a dialog, for lines that may be long. */
    private static JScrollPane text(List<String> lines) {
        JTextArea area = new JTextArea(String.join("\n", lines));
        area.setEditable(false);
        area.setOpaque(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setColumns(42);
        area.setRows(Math.min(14, lines.size() + 1));
        JScrollPane scroll = new JScrollPane(area);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        return scroll;
    }

    /** A booking in words: its facility, its day and its hours. */
    private String describe(BookingSummary booking) {
        return FacilityNames.of(booking.facilityName()) + " - " + DAY.format(booking.start()) + ", "
                + SlotTexts.of(booking.slots());
    }

    // ------------------------------------------------------------------ editing

    /**
     * Changes who attends a group booking in the form: the facility, the day and the
     * hours stay as they are.
     *
     * @param booking the booking whose attendees change.
     */
    public void startEditing(BookingSummary booking) {
        assert booking != null : "the booking cannot be null";
        writing = true;
        try {
            model.facilities().stream().filter(f -> f.getId() == booking.facilityId()).findFirst()
                    .ifPresent(facilityCombo::setSelectedItem);
            dayPicker.setDate(booking.start().toLocalDate());
            setSlots(booking.slots());
        } finally {
            writing = false;
        }
        chooseKind(BookingKind.GROUP);
        editing = Optional.of(booking);
        setChosenAttendees(model.otherLabels(booking));
        lockForEditing(true);
        tableDay = booking.start().toLocalDate();
        availabilityDay.setText(DAY.format(tableDay));
        clearRules();
        retitle();
        attendeesChange.run();
        followForm();
    }

    /** Leaves the change of the attendees and goes back to a new booking. */
    public void stopEditing() {
        if (editing.isEmpty())
            return;
        editing = Optional.empty();
        lockForEditing(false);
        retitle();
        clearForm();
        dayChanged();
    }

    private void lockForEditing(boolean locked) {
        facilityCombo.setEnabled(!locked);
        dayPicker.setEnabled(!locked);
        slotRows.forEach(row -> row.setEnabled(!locked));
        individualButton.setEnabled(!locked);
        groupButton.setEnabled(!locked);
        stopEditingButton.setVisible(locked);
    }

    private void retitle() {
        boolean changing = editing.isPresent();
        formTitle.setText(Messages.text(changing ? "booking.edit.title" : "booking.new"));
        bookButton.setText(Messages.text(changing ? "booking.edit.save" : "booking.book"));
        stopEditingButton.setText(Messages.text("booking.edit.stop"));
        stopEditingButton.setVisible(changing);
    }

    // ------------------------------------------------------------------ the table of a day

    private void setupAvailabilityTable() {
        availabilityTable.setRowHeight(HOUR_ROW_HEIGHT);
        availabilityTable.setRowSelectionAllowed(false);
        availabilityTable.setCellSelectionEnabled(false);
        availabilityTable.setFocusable(false);
        availabilityTable.getTableHeader().setReorderingAllowed(false);
        availabilityTable.setShowGrid(true);
        availabilityTable.setGridColor(CARD_BORDER);
        availabilityTable.setDefaultRenderer(Object.class, new HourRenderer());
        availabilityTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                int row = availabilityTable.rowAtPoint(event.getPoint());
                int column = availabilityTable.columnAtPoint(event.getPoint());
                chooseHour(row, column);
            }
        });
    }

    /** A click on an hour takes it or drops it, as the timeline of branding does. */
    private void chooseHour(int row, int column) {
        if (editing.isPresent() || row < 0 || column < 1 || row >= availabilityModel.days.size())
            return;
        FacilityDay day = availabilityModel.days.get(row);
        Optional<HourSlot> hour = availabilityModel.hourAt(row, column);
        if (hour.isEmpty())
            return;
        Optional<HourSelection> current = facility().filter(f -> f.getId() == day.facility().getId())
                .filter(f -> day.day().equals(formDay())).map(f -> new HourSelection(f.getId(), day.day(), slots()));
        Optional<HourSelection> next = HourSelection.toggle(current, day, hour.get().start());
        if (next.isEmpty())
            return;
        writing = true;
        try {
            model.facilities().stream().filter(f -> f.getId() == day.facility().getId()).findFirst()
                    .ifPresent(facilityCombo::setSelectedItem);
            dayPicker.setDate(day.day());
        } finally {
            writing = false;
        }
        boolean otherDay = !day.day().equals(tableDay);
        if (next.get().slots().isEmpty())
            setSlots(List.of());
        else
            setSlots(next.get().slots());
        if (slotRows.isEmpty())
            setSlots(List.of(new Stretch(day.day().atTime(DEFAULT_START),
                    day.day().atTime(DEFAULT_START.plusHours(1)))));
        if (otherDay)
            dayChanged();
        else
            followForm();
    }

    /** Whether an hour of a facility is among the slots of the form. */
    private boolean chosen(FacilityDay day, HourSlot hour) {
        return facility().filter(f -> f.getId() == day.facility().getId()).isPresent()
                && day.day().equals(formDay())
                && slots().stream().anyMatch(slot -> !hour.start().isBefore(slot.start())
                        && hour.start().isBefore(slot.end()));
    }

    /** The tone of a look of an hour. */
    static Tone toneOf(AvailabilityTexts.Look look) {
        return switch (look) {
            case FREE, SHARED -> SUCCESS;
            case GROUP, IN_USE, FULL -> ERROR;
            case YOURS -> HIGHLIGHT;
            case TOO_CLOSE, UNSTAFFED -> WARNING;
            case ONLY_LATER -> new Tone(new Color(0xEBEFD6), new Color(0x5E6B22));
            case UNAVAILABLE -> NEUTRAL;
        };
    }

    /** What an hour says inside it, short: places for a shared hour, the look for the rest. */
    private static String cellText(FacilityDay day, HourSlot hour, AvailabilityTexts.Look look) {
        return switch (look) {
            case FREE -> "";
            case SHARED -> Messages.format("booking.timeline.places", hour.placesTaken(),
                    day.facility().knownCapacity().orElse(0));
            case UNAVAILABLE -> hour.asFirst().stream().anyMatch(r -> r.code().equals("booking.time.past"))
                    ? Messages.text("booking.timeline.PAST")
                    : Messages.text("booking.timeline.UNAVAILABLE");
            default -> Messages.text("booking.timeline." + look.name());
        };
    }

    private void renderLegend() {
        legend.removeAll();
        List<AvailabilityTexts.Look> shown = new ArrayList<>();
        for (AvailabilityTexts.Look look : AvailabilityTexts.Look.values())
            if (shown.stream().noneMatch(other -> other.text().equals(look.text())))
                shown.add(look);
        for (int i = 0; i < shown.size(); i++)
            legend.add(chip(new JLabel(shown.get(i).text()), toneOf(shown.get(i))), i == 4 ? "wrap" : "");
        JLabel choice = new JLabel(Messages.text("booking.timeline.legend.selection"));
        chip(choice, INFO);
        choice.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(ACCENT, 2),
                BorderFactory.createEmptyBorder(0, 6, 0, 6)));
        legend.add(choice);
        legend.revalidate();
    }

    /** The table of a day: one row per facility, one column per hour it opens. */
    private static final class AvailabilityModel extends AbstractTableModel {
        private static final long serialVersionUID = 1L;
        private transient List<FacilityDay> days = List.of();

        private void setDays(List<FacilityDay> days) {
            this.days = List.copyOf(days);
            fireTableStructureChanged();
        }

        private Optional<HourSlot> hourAt(int row, int column) {
            if (row < 0 || row >= days.size() || column < 1)
                return Optional.empty();
            List<HourSlot> hours = days.get(row).hours();
            return column - 1 < hours.size() ? Optional.of(hours.get(column - 1)) : Optional.empty();
        }

        @Override
        public int getRowCount() {
            return days.size();
        }

        @Override
        public int getColumnCount() {
            return 1 + (int) java.time.Duration.between(BookingPolicy.OPENS, BookingPolicy.CLOSES).toHours();
        }

        @Override
        public String getColumnName(int column) {
            return column == 0 ? Messages.text("booking.facility")
                    : HOUR.format(BookingPolicy.OPENS.plusHours(column - 1L));
        }

        @Override
        public Object getValueAt(int row, int column) {
            return column == 0 ? days.get(row) : hourAt(row, column).orElse(null);
        }

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    }

    /** Paints the facility of a row, or an hour in the tone of how it looks. */
    private final class HourRenderer extends DefaultTableCellRenderer {
        private static final long serialVersionUID = 1L;
        private final Border chosenBorder = BorderFactory.createLineBorder(ACCENT, 2);
        private final Border plain = BorderFactory.createEmptyBorder(0, 6, 0, 6);

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected, boolean focused,
                int row, int column) {
            super.getTableCellRendererComponent(table, "", false, false, row, column);
            setBorder(plain);
            setToolTipText(null);
            FacilityDay day = availabilityModel.days.get(row);
            if (column == 0) {
                setHorizontalAlignment(SwingConstants.LEFT);
                setBackground(CARD);
                setForeground(Color.BLACK);
                String caption = BookingPolicy.STAFFED.holds(day.facility())
                        ? day.facility().knownCapacity()
                                .map(capacity -> Messages.format("booking.timeline.capacity", capacity)).orElse("")
                        : Messages.text("booking.timeline.unstaffed");
                setText(html("<b>" + escape(FacilityNames.of(day.facility().getName())) + "</b><br><font color='#"
                        + Integer.toHexString(MUTED.getRGB() & 0xFFFFFF) + "'>" + escape(caption) + "</font>"));
                return this;
            }
            if (!(value instanceof HourSlot hour))
                return this;
            AvailabilityTexts.Look look = AvailabilityTexts.lookOf(day, hour);
            Tone tone = toneOf(look);
            setHorizontalAlignment(SwingConstants.CENTER);
            setBackground(tone.tint());
            setForeground(tone.ink());
            setText(cellText(day, hour, look));
            String reasons = hour.asFirst().stream().map(BookingView.this::describe).distinct()
                    .collect(Collectors.joining(". "));
            setToolTipText(HOUR.format(hour.start()) + " - " + HOUR.format(hour.end()) + ": " + look.text()
                    + (reasons.isEmpty() ? "" : ". " + reasons));
            if (chosen(day, hour)) {
                setBorder(chosenBorder);
                setBackground(INFO.tint());
                setForeground(INFO.ink());
            }
            return this;
        }
    }

    // ------------------------------------------------------------------ the bookings

    private void setupBookingsTable() {
        bookingsTable.setRowHeight(ROW_HEIGHT);
        bookingsTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        bookingsTable.getTableHeader().setReorderingAllowed(false);
        bookingsTable.setShowHorizontalLines(true);
        bookingsTable.setShowVerticalLines(false);
        bookingsTable.setGridColor(CARD_BORDER);
        bookingsTable.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                    boolean focused, int row, int column) {
                super.getTableCellRendererComponent(table, value, selected, false, row, column);
                setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
                BookingSummary booking = bookingsModel.at(row);
                if (!selected) {
                    setBackground(CARD);
                    setForeground(Color.BLACK);
                    if (column == BookingsModel.STATE)
                        setForeground(stateTone(booking).ink());
                    if (column == BookingsModel.KIND)
                        setForeground(INFO.ink());
                }
                setFont(getFont().deriveFont(column == BookingsModel.WHEN || column == BookingsModel.STATE
                        ? Font.BOLD : Font.PLAIN));
                setToolTipText(column == BookingsModel.ATTENDEES ? String.valueOf(value)
                        : Messages.text("booking.card.open"));
                return this;
            }
        });
    }

    private Optional<BookingSummary> selectedBooking() {
        int row = bookingsTable.getSelectedRow();
        return row < 0 ? Optional.empty() : Optional.of(bookingsModel.at(bookingsTable.convertRowIndexToModel(row)));
    }

    private void enableBookingActions() {
        Optional<BookingSummary> booking = selectedBooking();
        boolean changeable = booking.filter(model::canChange).isPresent();
        detailsButton.setEnabled(booking.isPresent());
        changeAttendeesButton.setVisible(changeAttendeesAction.isPresent());
        changeAttendeesButton.setEnabled(changeable && booking.get().kind() == BookingKind.GROUP);
        cancelButton.setVisible(cancelAction.isPresent());
        cancelButton.setEnabled(changeable);
        String why = booking.flatMap(model::whyItCannotChange).orElse(null);
        cancelButton.setToolTipText(why);
        changeAttendeesButton.setToolTipText(why);
    }

    private static Tone stateTone(BookingSummary booking) {
        return switch (booking.state()) {
            case ACTIVE -> SUCCESS;
            case DONE -> NEUTRAL;
            case CANCELLED -> ERROR;
        };
    }

    /** How an attendee reads among the others: by their label, or as a deleted person once erased. */
    private static String shown(Attendee attendee) {
        return attendee.erased() ? PersonNames.of("", "") : attendee.label();
    }

    private static String stateText(BookingSummary booking) {
        return switch (booking.state()) {
            case ACTIVE -> Messages.text("booking.status.ACTIVE");
            case DONE -> Messages.text("booking.state.done");
            case CANCELLED -> Messages.text("booking.status.CANCELLED");
        };
    }

    /**
     * Marks the booking just made or changed in the list.
     *
     * @param bookingId the booking.
     */
    public void showMade(long bookingId) {
        for (int row = 0; row < bookingsModel.getRowCount(); row++)
            if (bookingsModel.at(row).id() == bookingId) {
                bookingsTable.setRowSelectionInterval(row, row);
                bookingsTable.scrollRectToVisible(bookingsTable.getCellRect(row, 0, true));
                return;
            }
    }

    /** @return the filters and the sort chosen for the list. */
    public BookingCriteria criteria() {
        BookingCriteria criteria = new BookingCriteria();
        int kindIndex = kindFilter.getSelectedIndex();
        criteria.setKind(kindIndex <= 0 ? Optional.empty() : Optional.of(BookingKind.values()[kindIndex - 1]));
        int stateIndex = stateFilter.getSelectedIndex();
        criteria.setState(BookingCriteria.State.values()[Math.max(0, stateIndex)]);
        criteria.setSort(BookingCriteria.SortableColumns.values()[Math.max(0, sortChoice.getSelectedIndex())]);
        criteria.setAscending(directionChoice.getSelectedIndex() == 1);
        return criteria;
    }

    /**
     * Clears the filters of the list, keeping the sort, without asking for the list:
     * whoever clears them loads the page they need.
     *
     * @return the criteria without filters.
     */
    public BookingCriteria clearFilters() {
        writing = true;
        try {
            kindFilter.setSelectedIndex(0);
            stateFilter.setSelectedIndex(0);
        } finally {
            writing = false;
        }
        return criteria();
    }

    /** The bookings of the member as a table: when, where, what, its state and who attends. */
    private static final class BookingsModel extends AbstractTableModel {
        private static final long serialVersionUID = 1L;
        static final int WHEN = 0;
        static final int FACILITY = 1;
        static final int KIND = 2;
        static final int STATE = 3;
        static final int ATTENDEES = 4;
        private transient List<BookingSummary> bookings = List.of();

        private void setBookings(List<BookingSummary> bookings) {
            this.bookings = List.copyOf(bookings);
            fireTableDataChanged();
        }

        private BookingSummary at(int row) {
            return bookings.get(row);
        }

        @Override
        public int getRowCount() {
            return bookings.size();
        }

        @Override
        public int getColumnCount() {
            return 5;
        }

        @Override
        public String getColumnName(int column) {
            return switch (column) {
                case WHEN -> Messages.text("booking.day");
                case FACILITY -> Messages.text("booking.facility");
                case KIND -> Messages.text("booking.filter.kind");
                case STATE -> Messages.text("booking.filter.state");
                default -> Messages.text("booking.attendees.column");
            };
        }

        @Override
        public Object getValueAt(int row, int column) {
            BookingSummary booking = bookings.get(row);
            return switch (column) {
                case WHEN -> DAY.format(booking.start()) + "  " + SlotTexts.of(booking.slots());
                case FACILITY -> FacilityNames.of(booking.facilityName());
                case KIND -> Messages.text("booking.kind." + booking.kind().name());
                case STATE -> stateText(booking);
                default -> booking.attendees().stream().map(BookingView::shown).collect(Collectors.joining(", "));
            };
        }

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    }

    // ------------------------------------------------------------------ texts and painting

    /** Puts every text in the language in use. */
    public void retranslate() {
        setTitle(Messages.text("window.title.bookings"));
        viewMenu.retranslate();
        titleLabel.setText(Messages.text("booking.title"));
        subtitleLabel.setText(Messages.text("booking.subtitle"));
        facilityLabel.setText(Messages.text("booking.facility"));
        dayLabel.setText(Messages.text("booking.day"));
        hoursLabel.setText(Messages.text("booking.hours"));
        addSlotButton.setText("+ " + Messages.text("booking.hours.add"));
        addSlotButton.setToolTipText(Messages.format("booking.hours.most", BookingPolicy.MAXIMUM_HOURS));
        individualButton.setText(Messages.text("booking.kind.INDIVIDUAL"));
        groupButton.setText(Messages.text("booking.kind.GROUP"));
        attendeesLabel.setText(Messages.text("booking.attendees"));
        attendeeSearch.setToolTipText(Messages.text("booking.attendees.search"));
        attendeeSearch.putClientProperty("JTextField.placeholderText", Messages.text("booking.attendees.search"));
        addAttendeeButton.setText(Messages.text("booking.attendees.add"));
        removeAttendeeButton.setText(Messages.text("booking.attendees.remove"));
        aloneLabel.setText(html(escape(Messages.text("booking.attendees.alone"))));
        availabilityTitle.setText(Messages.text("booking.availability"));
        previousDay.setToolTipText(Messages.text("booking.day.previous"));
        nextDay.setToolTipText(Messages.text("booking.day.next"));
        refreshAvailabilityButton.setText(Messages.text("button.refresh"));
        bookingsTitle.setText(Messages.text("booking.mine"));
        kindFilterLabel.setText(Messages.text("booking.filter.kind"));
        stateFilterLabel.setText(Messages.text("booking.filter.state"));
        sortLabel.setText(Messages.text("booking.sort"));
        directionLabel.setText(Messages.text("booking.sort.direction"));
        refreshBookingsButton.setText(Messages.text("button.refresh"));
        detailsButton.setText(Messages.text("booking.details.open"));
        changeAttendeesButton.setText(Messages.text("booking.changeAttendees"));
        cancelButton.setText(Messages.text("booking.cancel"));
        previousPage.setText(Messages.text("list.previous"));
        nextPage.setText(Messages.text("list.next"));
        closeButton.setText(Messages.text("button.close"));
        fillFilters();
        retitle();
        chooseKind(kind);
        renderLegend();
        availabilityModel.fireTableStructureChanged();
        bookingsModel.fireTableStructureChanged();
        render();
    }

    /** Fills the combos of the filters in the language in use, keeping what was chosen. */
    private void fillFilters() {
        writing = true;
        try {
            refill(kindFilter, Messages.text("booking.filter.kind.any"), List.of(BookingKind.values()).stream()
                    .map(value -> Messages.text("booking.kind." + value.name())).toList());
            refill(stateFilter, Messages.text("booking.filter.state.any"),
                    List.of(Messages.text("booking.status.ACTIVE"), Messages.text("booking.state.done"),
                            Messages.text("booking.status.CANCELLED")));
            int sort = Math.max(0, sortChoice.getSelectedIndex());
            sortChoice.removeAllItems();
            for (BookingCriteria.SortableColumns column : BookingCriteria.SortableColumns.values())
                sortChoice.addItem(Messages.text("booking.sort." + column.name()));
            sortChoice.setSelectedIndex(sort);
            int direction = Math.max(0, directionChoice.getSelectedIndex());
            directionChoice.removeAllItems();
            directionChoice.addItem(Messages.text("booking.sort.descending"));
            directionChoice.addItem(Messages.text("booking.sort.ascending"));
            directionChoice.setSelectedIndex(direction);
        } finally {
            writing = false;
        }
    }

    private static void refill(JComboBox<String> combo, String any, List<String> values) {
        int chosenIndex = Math.max(0, combo.getSelectedIndex());
        combo.removeAllItems();
        combo.addItem(any);
        values.forEach(combo::addItem);
        combo.setSelectedIndex(Math.min(chosenIndex, combo.getItemCount() - 1));
    }

    /**
     * Paints the model: the facilities of the form, the table of the day, the
     * bookings and their pages. It never acts: it only shows.
     */
    public void render() {
        renderFacilities();
        availabilityDay.setText(DAY.format(tableDay));
        availabilityModel.setDays(model.availability());
        availabilityTable.setPreferredScrollableViewportSize(new java.awt.Dimension(0,
                Math.max(1, model.availability().size()) * HOUR_ROW_HEIGHT + 30));
        int height = Math.max(1, model.availability().size()) * HOUR_ROW_HEIGHT
                + availabilityTable.getTableHeader().getPreferredSize().height + 6;
        availabilityScroll.setMinimumSize(new java.awt.Dimension(0, height));
        availabilityScroll.setPreferredSize(new java.awt.Dimension(0, height));
        availabilityTable.revalidate();
        if (availabilityTable.getColumnModel().getColumnCount() > 0)
            availabilityTable.getColumnModel().getColumn(0).setPreferredWidth(NAME_COLUMN_WIDTH);
        bookingsModel.setBookings(model.bookings());
        bookingsCards.show(bookingsHolder, model.bookings().isEmpty() ? "empty" : "list");
        emptyBookings.setText(Messages.text(model.isFiltered() ? "booking.empty.filtered" : "booking.empty"));
        countLabel.setText(model.totalElements() == 0 ? ""
                : Messages.format("list.pagination", model.firstResult(), model.lastResult(), model.totalElements()));
        pageLabel.setText(Messages.format("list.pagination.page", model.pageNumber() + 1,
                Math.max(1, model.totalPages())));
        previousPage.setEnabled(model.pageNumber() > 0);
        nextPage.setEnabled(model.pageNumber() + 1 < model.totalPages());
        enableBookingActions();
        fillMembers();
        followForm();
    }

    /** Puts the facilities in the combo when they change, keeping the one chosen. */
    private void renderFacilities() {
        List<Facility> current = IntStream.range(0, facilityCombo.getItemCount()).mapToObj(facilityCombo::getItemAt)
                .toList();
        if (current.equals(model.facilities()))
            return;
        Optional<Long> chosenId = facility().map(Facility::getId);
        writing = true;
        try {
            DefaultComboBoxModel<Facility> items = new DefaultComboBoxModel<>();
            model.facilities().forEach(items::addElement);
            facilityCombo.setModel(items);
            facilityCombo.setSelectedIndex(-1);
            chosenId.flatMap(id -> model.facilities().stream().filter(f -> f.getId() == id).findFirst())
                    .ifPresent(facilityCombo::setSelectedItem);
        } finally {
            writing = false;
        }
    }

    private static String html(String body) {
        return "<html>" + body + "</html>";
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** A row of the hours of the form: the start and the end of one slot, on the hour. */
    private final class SlotRow {
        private final JComboBox<LocalTime> start = new JComboBox<>();
        private final JComboBox<LocalTime> end = new JComboBox<>();
        private final JButton remove = new JButton("x");
        private final JPanel panel = new JPanel(new MigLayout("insets 0, fillx", "[grow,fill]6[]6[grow,fill]6[]",
                "[]"));

        private SlotRow() {
            for (LocalTime hour = BookingPolicy.OPENS; hour.isBefore(BookingPolicy.CLOSES); hour = hour.plusHours(1))
                start.addItem(hour);
            for (LocalTime hour = BookingPolicy.OPENS.plusHours(1); !hour.isAfter(BookingPolicy.CLOSES); hour = hour
                    .plusHours(1)) {
                end.addItem(hour);
                if (hour.equals(BookingPolicy.CLOSES))
                    break;
            }
            DefaultListCellRenderer hours = new DefaultListCellRenderer() {
                private static final long serialVersionUID = 1L;

                @Override
                public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                        boolean selected, boolean focused) {
                    super.getListCellRendererComponent(list, value, index, selected, focused);
                    if (value instanceof LocalTime time)
                        setText(HOUR.format(time));
                    return this;
                }
            };
            start.setRenderer(hours);
            end.setRenderer(hours);
            remove.setToolTipText(Messages.text("booking.hours.remove"));
            start.addActionListener(event -> followForm());
            end.addActionListener(event -> followForm());
            remove.addActionListener(event -> removeSlot(this));
            panel.setOpaque(false);
            panel.add(start);
            panel.add(new JLabel("-"));
            panel.add(end);
            panel.add(remove);
        }

        private void show(Stretch slot) {
            start.setSelectedItem(slot.start().toLocalTime());
            end.setSelectedItem(slot.end().toLocalTime());
        }

        private Optional<Stretch> slotOn(LocalDate day) {
            if (!(start.getSelectedItem() instanceof LocalTime from) || !(end.getSelectedItem() instanceof LocalTime to)
                    || !to.isAfter(from))
                return Optional.empty();
            return Optional.of(new Stretch(day.atTime(from), day.atTime(to)));
        }

        private void setEnabled(boolean enabled) {
            start.setEnabled(enabled);
            end.setEnabled(enabled);
            remove.setEnabled(enabled);
        }
    }
}
