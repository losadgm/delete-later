package ips103.app.presentation.swing.dashboard;

import java.awt.Font;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;

import com.github.lgooddatepicker.components.DatePicker;

import ips103.app.domain.value.Period;
import ips103.app.domain.value.ReportingPeriod;
import ips103.app.domain.value.ReportingPeriod.Kind;
import ips103.app.presentation.utils.i18n.Messages;
import net.miginfocom.swing.MigLayout;

/**
 * The days the dashboard measures: a week, a month or a year, moved with the arrows
 * beside it, or the days between two dates, read when Show is pressed.
 */
final class PeriodPicker extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/uuuu");

    private final transient Clock clock;
    private final EnumMap<Kind, JToggleButton> tabs = new EnumMap<>(Kind.class);
    private final JButton previous = new JButton("<");
    private final JLabel shown = new JLabel("", SwingConstants.CENTER);
    private final JButton next = new JButton(">");
    private final JLabel fromLabel = new JLabel();
    private final DatePicker fromField = new DatePicker();
    private final JLabel toLabel = new JLabel();
    private final DatePicker toField = new DatePicker();
    private final JButton show = new JButton();
    private Kind kind = Kind.MONTH;
    private LocalDate from;
    private LocalDate to;
    /** {@code true} while the picker writes the dates itself, so it does not take them as typed. */
    private boolean writing;
    private transient Runnable changeAction = () -> {
    };

    /**
     * Creates the picker on the month of today.
     *
     * @param clock clock of the application, which tells what today is.
     */
    PeriodPicker(Clock clock) {
        super(new MigLayout("insets 0, hidemode 3", "[][][][]16[][220!][]16[][]12[][]12[]", "[]"));
        assert clock != null : "the clock is needed";
        this.clock = clock;
        setOpaque(false);
        ButtonGroup group = new ButtonGroup();
        for (Kind each : Kind.values()) {
            JToggleButton tab = new JToggleButton();
            tab.addActionListener(event -> chooseKind(each));
            group.add(tab);
            tabs.put(each, tab);
            add(tab);
        }
        shown.setFont(shown.getFont().deriveFont(Font.BOLD));
        show.setFont(show.getFont().deriveFont(Font.BOLD));
        add(previous);
        add(shown, "growx");
        add(next);
        add(fromLabel);
        add(fromField);
        add(toLabel);
        add(toField);
        add(show);
        fromLabel.setLabelFor(fromField.getComponentDateTextField());
        toLabel.setLabelFor(toField.getComponentDateTextField());
        previous.addActionListener(event -> move(period().previous()));
        next.addActionListener(event -> move(period().next()));
        show.addActionListener(event -> changeAction.run());
        wireDay(fromField, () -> from, day -> from = day);
        wireDay(toField, () -> to, day -> to = day);
        choose(ReportingPeriod.containing(Kind.MONTH, LocalDate.now(clock)));
        retranslate();
    }

    /** @param action reads the metrics of the days chosen, whenever they change or Show is pressed. */
    void onChange(Runnable action) {
        assert action != null : "the action cannot be null";
        changeAction = action;
    }

    /** @return how the days are chosen. */
    Kind kind() {
        return kind;
    }

    /** @return the first day chosen. */
    LocalDate from() {
        return from;
    }

    /** @return the last day chosen, which may come before the first one in a range. */
    LocalDate to() {
        return to;
    }

    /** @return the button that reads the days between two dates. */
    JButton showButton() {
        return show;
    }

    /** @return the button that chooses a week, a month, a year or a range (for tests). */
    JToggleButton tab(Kind each) {
        return tabs.get(each);
    }

    /** @return the button that goes to the period before (for tests). */
    JButton previousButton() {
        return previous;
    }

    /** @return the button that goes to the period after (for tests). */
    JButton nextButton() {
        return next;
    }

    /**
     * Chooses a period without reading it.
     *
     * @param period the period.
     */
    void choose(ReportingPeriod period) {
        kind = period.kind();
        from = period.from();
        to = period.to();
        render();
    }

    /**
     * Chooses the days between two dates without reading them; the last may come
     * before the first, as someone may type it.
     *
     * @param first first day.
     * @param last  last day.
     */
    void chooseRange(LocalDate first, LocalDate last) {
        kind = Kind.RANGE;
        from = first;
        to = last;
        render();
    }

    /** @return the week, month, year or days chosen, whose days may be out of order in a range. */
    ReportingPeriod period() {
        return new ReportingPeriod(kind, new Period(from, to));
    }

    /** Applies the language in use. */
    void retranslate() {
        tabs.forEach((each, tab) -> tab.setText(Messages.text("dashboard.period." + each.name())));
        previous.setToolTipText(Messages.text("dashboard.period.previous"));
        next.setToolTipText(Messages.text("dashboard.period.next"));
        previous.getAccessibleContext().setAccessibleName(Messages.text("dashboard.period.previous"));
        next.getAccessibleContext().setAccessibleName(Messages.text("dashboard.period.next"));
        fromLabel.setText(Messages.text("dashboard.from"));
        toLabel.setText(Messages.text("dashboard.to"));
        show.setText(Messages.text("dashboard.show"));
        render();
    }

    /**
     * Writes a week, a month or a year as the picker shows it.
     *
     * @param period the period.
     * @return its name, such as {@code November 2026}.
     */
    static String nameOf(ReportingPeriod period) {
        return switch (period.kind()) {
            case WEEK -> Messages.format("dashboard.period.week", DAY.format(period.from()), DAY.format(period.to()));
            case MONTH -> capitalized(DateTimeFormatter.ofPattern("LLLL uuuu", Messages.locale())
                    .format(period.from()));
            case YEAR -> String.valueOf(period.from().getYear());
            case RANGE -> Messages.format("dashboard.period.range", DAY.format(period.from()),
                    DAY.format(period.to()));
        };
    }

    /** A week, a month or a year chosen reads at once; the days of a range wait for Show. */
    private void chooseKind(Kind chosen) {
        if (chosen == Kind.RANGE) {
            kind = Kind.RANGE;
            render();
            return;
        }
        LocalDate today = LocalDate.now(clock);
        move(ReportingPeriod.containing(chosen, to.isAfter(today) ? today : to));
    }

    private void move(ReportingPeriod period) {
        choose(period);
        changeAction.run();
    }

    private void render() {
        boolean range = kind == Kind.RANGE;
        tabs.forEach((each, tab) -> tab.setSelected(each == kind));
        List.of(previous, shown, next).forEach(part -> part.setVisible(!range));
        List.of(fromLabel, fromField, toLabel, toField, show).forEach(part -> part.setVisible(range));
        if (range) {
            writing = true;
            fromField.setDate(from);
            toField.setDate(to);
            writing = false;
        } else {
            ReportingPeriod period = period();
            shown.setText(nameOf(period));
            next.setEnabled(!period.next().from().isAfter(LocalDate.now(clock)));
        }
        revalidate();
        repaint();
    }

    /** A day of the range: what is typed or chosen is kept, and a field left empty shows its day again. */
    private void wireDay(DatePicker field, Supplier<LocalDate> day, Consumer<LocalDate> choose) {
        field.addDateChangeListener(event -> {
            if (writing)
                return;
            if (event.getNewDate() == null) {
                writing = true;
                field.setDate(day.get());
                writing = false;
            } else {
                choose.accept(event.getNewDate());
            }
        });
    }

    private static String capitalized(String text) {
        return text.isEmpty() ? text : text.substring(0, 1).toUpperCase(Messages.locale()) + text.substring(1);
    }
}
