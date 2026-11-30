package ips103.app.presentation.swing.timetable;

import java.awt.Color;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.Toolkit;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.text.ParseException;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;
import java.util.Optional;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFormattedTextField;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.KeyStroke;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import javax.swing.text.DefaultFormatterFactory;

import ips103.app.domain.entity.WorkPeriod;
import ips103.app.presentation.utils.i18n.Messages;
import net.miginfocom.swing.MigLayout;

/**
 * Floating window that edits a work period: sets its start and end time, or
 * removes it.
 */
final class PeriodDialog {
    private static final Color ERROR = new Color(0xD93025);
    private static final Color BORDER = new Color(0xB0B4B8);

    private PeriodDialog() {
    }

    /**
     * Shows the window that edits a work period.
     *
     * @param parent component that opens the window.
     * @param x      horizontal position of the window.
     * @param y      vertical position of the window.
     * @param model  state of the timetable.
     * @param day    day of the work period to edit.
     */
    static void show(JComponent parent, int x, int y, WeekTimetableModel model, DayOfWeek day) {
        Optional<WorkPeriod> optional = model.period(day);
        if (optional.isEmpty())
            return;
        WorkPeriod period = optional.get();

        JLabel message = new JLabel(" ");
        message.setForeground(ERROR);
        message.setPreferredSize(new Dimension(220, 16));
        TimePair times = new TimePair(model, period.getStart(), period.getEnd());

        JButton remove = new JButton(Messages.text("button.delete"));
        JButton cancel = new JButton(Messages.text("button.cancel"));
        JButton accept = new JButton(Messages.text("button.accept"));
        JPanel buttons = new JPanel(new MigLayout("insets 0", "[]push[][]", "[]"));
        buttons.add(remove);
        buttons.add(cancel);
        buttons.add(accept);

        JPanel panel = new JPanel(new MigLayout("wrap 2, insets 12", "[][grow,fill]", "[]8[]8[]8[]8[]12[]"));
        panel.setBorder(BorderFactory.createLineBorder(BORDER));
        panel.add(new JLabel(model.dayName(day)), "span 2");
        panel.add(new JLabel(Messages.text("period.start")));
        panel.add(times.startSpinner());
        panel.add(new JLabel(Messages.text("period.end")));
        panel.add(times.endSpinner());
        panel.add(new JLabel(periodDuration(model)), "span 2, growx");
        panel.add(message, "span 2, growx");
        panel.add(buttons, "span 2, growx");

        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(parent), Dialog.ModalityType.MODELESS);
        dialog.setUndecorated(true);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        dialog.setContentPane(panel);
        dialog.getRootPane().setDefaultButton(accept);
        dialog.getRootPane().registerKeyboardAction(event -> dialog.dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        closeWhenItLosesFocus(dialog);
        dialog.pack();
        placeAt(dialog, parent, x, y);

        cancel.addActionListener(event -> dialog.dispose());
        remove.addActionListener(event -> {
            model.remove(day);
            dialog.dispose();
        });
        accept.addActionListener(event -> {
            times.commitEdits();
            Optional<String> error = validate(model, times.start(), times.end());
            if (error.isPresent()) {
                message.setText(error.get());
                return;
            }
            period.setStart(times.start());
            period.setEnd(times.end());
            model.put(period);
            dialog.dispose();
        });

        dialog.setVisible(true);
        SwingUtilities.invokeLater(times::focusStart);
    }

    /** Closes the window when the user clicks outside it, like a floating menu. */
    private static void closeWhenItLosesFocus(JDialog dialog) {
        dialog.addWindowFocusListener(new WindowAdapter() {
            private boolean focused;

            @Override
            public void windowGainedFocus(WindowEvent event) {
                focused = true;
            }

            @Override
            public void windowLostFocus(WindowEvent event) {
                if (focused)
                    dialog.dispose();
            }
        });
    }

    private static void placeAt(JDialog dialog, JComponent parent, int x, int y) {
        Point origin = parent.getLocationOnScreen();
        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        int adjustedX = Math.max(0, Math.min(origin.x + x, screen.width - dialog.getWidth()));
        int adjustedY = Math.max(0, Math.min(origin.y + y, screen.height - dialog.getHeight()));
        dialog.setLocation(adjustedX, adjustedY);
    }

    private static Optional<String> validate(WeekTimetableModel model, LocalTime start, LocalTime end) {
        if (!start.isBefore(end))
            return Optional.of(Messages.text("period.startBeforeEnd"));
        long minutes = Duration.between(start, end).toMinutes();
        if (minutes < model.minDurationMinutes() || minutes > model.maxDurationMinutes())
            return Optional.of(Messages.format("period.mustLast", periodDuration(model)));
        return Optional.empty();
    }

    private static String periodDuration(WeekTimetableModel model) {
        int minHours = model.minDurationMinutes() / 60;
        int maxHours = model.maxDurationMinutes() / 60;
        return minHours == maxHours ? Messages.format("period.hours", minHours)
                : Messages.format("period.hoursRange", minHours, maxHours);
    }

    /**
     * Creates a spinner of the minutes of the day that shows them as {@code HH:mm}
     * and moves them one minute at a time.
     */
    private static JSpinner timeSpinner(int minutes) {
        JSpinner spinner = new JSpinner(new SpinnerNumberModel(minutes, TimetableGeometry.FIRST_MINUTE,
                TimetableGeometry.LAST_MINUTE, 1));
        JFormattedTextField field = ((JSpinner.DefaultEditor) spinner.getEditor()).getTextField();
        field.setFormatterFactory(new DefaultFormatterFactory(new TimeFormatter()));
        field.setColumns(5);
        return spinner;
    }

    private static void commit(JSpinner spinner) {
        try {
            spinner.commitEdit();
        } catch (ParseException error) {
            // The spinner keeps its previous value.
        }
    }

    private static int minutesOf(LocalTime time) {
        return time.getHour() * 60 + time.getMinute();
    }

    private static LocalTime timeOf(int minutes) {
        return LocalTime.of(minutes / 60, minutes % 60);
    }

    private static String timeText(int minutes) {
        return String.format("%02d:%02d", minutes / 60, minutes % 60);
    }

    private static int parseMinutes(String text) throws ParseException {
        String[] parts = text.trim().split(":");
        if (parts.length != 2)
            throw new ParseException("A time is written as HH:mm: " + text, 0);
        try {
            int hours = Integer.parseInt(parts[0].trim());
            int minutes = Integer.parseInt(parts[1].trim());
            if (hours < 0 || hours > 23 || minutes < 0 || minutes > 59)
                throw new ParseException("The time is outside the day: " + text, 0);
            return hours * 60 + minutes;
        } catch (NumberFormatException error) {
            throw new ParseException("A time is written as HH:mm: " + text, 0);
        }
    }

    /** Shows the minutes of the day of a spinner as {@code HH:mm}. */
    private static final class TimeFormatter extends JFormattedTextField.AbstractFormatter {
        private static final long serialVersionUID = 1L;

        @Override
        public Object stringToValue(String text) throws ParseException {
            return parseMinutes(text);
        }

        @Override
        public String valueToString(Object value) {
            return timeText((Integer) value);
        }
    }

    /**
     * The two spinners of the times of a work period: editing one moves the other,
     * so that the period always lasts a duration it can have and stays inside the
     * day.
     */
    static final class TimePair {
        private final JSpinner start;
        private final JSpinner end;
        private final int minMinutes;
        private final int maxMinutes;
        private boolean syncing;

        TimePair(WeekTimetableModel model, LocalTime from, LocalTime to) {
            this.minMinutes = model.minDurationMinutes();
            this.maxMinutes = model.maxDurationMinutes();
            this.start = timeSpinner(minutesOf(from));
            this.end = timeSpinner(minutesOf(to));
            start.addChangeListener(event -> sync(true));
            end.addChangeListener(event -> sync(false));
        }

        JSpinner startSpinner() {
            return start;
        }

        JSpinner endSpinner() {
            return end;
        }

        LocalTime start() {
            return timeOf(minutes(start));
        }

        LocalTime end() {
            return timeOf(minutes(end));
        }

        void commitEdits() {
            commit(start);
            commit(end);
        }

        void focusStart() {
            ((JSpinner.DefaultEditor) start.getEditor()).getTextField().requestFocusInWindow();
        }

        /** Moves the time that was not edited, to keep the duration allowed. */
        private void sync(boolean startEdited) {
            if (syncing)
                return;
            syncing = true;
            try {
                int from = minutes(start);
                int to = minutes(end);
                int duration = Math.max(minMinutes, Math.min(maxMinutes, to - from));
                if (startEdited) {
                    from = Math.max(TimetableGeometry.FIRST_MINUTE,
                            Math.min(TimetableGeometry.LAST_MINUTE - duration, from));
                    to = from + duration;
                } else {
                    to = Math.max(TimetableGeometry.FIRST_MINUTE + duration,
                            Math.min(TimetableGeometry.LAST_MINUTE, to));
                    from = to - duration;
                }
                start.setValue(from);
                end.setValue(to);
            } finally {
                syncing = false;
            }
        }

        private static int minutes(JSpinner spinner) {
            return (Integer) spinner.getValue();
        }
    }
}
