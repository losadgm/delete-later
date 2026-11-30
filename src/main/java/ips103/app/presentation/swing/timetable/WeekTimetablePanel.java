package ips103.app.presentation.swing.timetable;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import javax.swing.JComponent;
import javax.swing.JViewport;
import javax.swing.Scrollable;

import ips103.app.domain.entity.WorkPeriod;
import ips103.app.domain.value.WorkdayType;
import ips103.app.presentation.utils.i18n.Messages;

/**
 * Interactive weekly timetable: the work periods are placed, moved and edited
 * with the mouse.
 */
public class WeekTimetablePanel extends JComponent implements Scrollable {
    private static final long serialVersionUID = 1L;

    static final int HOUR_COLUMN_WIDTH = 54;
    /** Narrowest day column; the days grow when the panel is wider. */
    static final int MIN_DAY_WIDTH = 92;
    static final int HEADER_HEIGHT = 34;
    /** Room under the axis for the label of the last hour. */
    static final int BOTTOM_LABEL_HEIGHT = 12;
    private static final int CARD_INSET = 5;
    private static final int EDGE_MARGIN = 5;

    private static final Color BACKGROUND = new Color(0xFFFFFF);
    private static final Color HEADER_BACKGROUND = new Color(0xF1F3F4);
    private static final Color FREE_DAY_BACKGROUND = new Color(0xFAFBFC);
    private static final Color HOUR_LINE = new Color(0xDADCE0);
    private static final Color HALF_HOUR_LINE = new Color(0xEEF0F2);
    private static final Color TEXT = new Color(0x3C4043);
    private static final Color MUTED_TEXT = new Color(0x9AA0A6);
    private static final Color FULL_TIME_CARD = new Color(0x1A73E8);
    private static final Color PART_TIME_CARD = new Color(0x188038);
    private static final Color CARD_TEXT = Color.WHITE;
    private static final Color ERROR = new Color(0xD93025);

    private enum DragMode {
        NONE, MOVE, RESIZE_START, RESIZE_END
    }

    private final WeekTimetableModel model;
    private final TimetableGeometry geometry;
    private Consumer<String> messages = message -> {
    };
    private DragMode mode = DragMode.NONE;
    private DayOfWeek draggedDay;
    private DayOfWeek hoverDay;
    private int grabOffsetMinutes;

    /**
     * Creates the panel of a weekly timetable.
     *
     * @param model state of the timetable.
     */
    public WeekTimetablePanel(WeekTimetableModel model) {
        assert model != null : "model cannot be null";

        this.model = model;
        this.geometry = new TimetableGeometry();
        fitAxis();
        model.addChangeListener(periods -> repaint());
        TimetableMouse mouse = new TimetableMouse();
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    @Override
    public void setBounds(int x, int y, int width, int height) {
        super.setBounds(x, y, width, height);
        fitAxis();
        repaint();
    }

    /**
     * Sets the handler that shows the messages of the timetable.
     *
     * @param messages handler of the messages.
     */
    public void setMessageHandler(Consumer<String> messages) {
        assert messages != null : "the handler cannot be null";
        this.messages = messages;
    }

    TimetableGeometry geometry() {
        return geometry;
    }

    /** Stretches the axis to the height of the panel. */
    private void fitAxis() {
        geometry.fitInto(getHeight() - HEADER_HEIGHT - BOTTOM_LABEL_HEIGHT);
    }

    /** @return the pixel of the line of the last hour, where the grid ends. */
    private int axisBottom() {
        return HEADER_HEIGHT + geometry.yOf(geometry.lastMinute());
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(HOUR_COLUMN_WIDTH + model.days().size() * MIN_DAY_WIDTH,
                HEADER_HEIGHT + geometry.minimumHeight() + BOTTOM_LABEL_HEIGHT);
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
        return 24;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
        return visibleRect.height;
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        return getParent() instanceof JViewport && getParent().getHeight() > getPreferredSize().height;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(BACKGROUND);
        g.fillRect(0, 0, getWidth(), getHeight());
        paintDays(g);
        paintHours(g);
        paintPeriods(g);
        paintErrorOutline(g);
        g.dispose();
    }

    /** Outlines the timetable when the week breaks a rule. */
    private void paintErrorOutline(Graphics2D g) {
        if (!model.hasWeekError())
            return;
        g.setColor(ERROR);
        g.setStroke(new BasicStroke(2f));
        g.drawRect(1, 1, getWidth() - 2, getHeight() - 2);
    }

    private void paintDays(Graphics2D g) {
        List<DayOfWeek> days = model.days();
        for (int i = 0; i < days.size(); i++) {
            int x = columnLeft(i);
            DayOfWeek day = days.get(i);
            Optional<WorkPeriod> period = model.period(day);

            g.setColor(period.isEmpty() ? FREE_DAY_BACKGROUND : HEADER_BACKGROUND);
            g.fillRect(x, HEADER_HEIGHT, columnWidth(i), axisBottom() - HEADER_HEIGHT);

            g.setFont(getFont().deriveFont(Font.BOLD, 12f));
            g.setColor(model.hasError(day) ? ERROR : TEXT);
            g.drawString(model.dayName(day), x + 8, HEADER_HEIGHT - 18);

            g.setFont(getFont().deriveFont(Font.PLAIN, 11f));
            g.setColor(MUTED_TEXT);
            g.drawString(period.map(this::totalHours).orElse("—"), x + 8, HEADER_HEIGHT - 5);
        }
        g.setColor(HOUR_LINE);
        for (int i = 0; i <= days.size(); i++) {
            g.drawLine(columnLeft(i), 0, columnLeft(i), axisBottom());
        }
        // It starts after the hour column, so it does not cross the first label.
        g.drawLine(HOUR_COLUMN_WIDTH, HEADER_HEIGHT, getWidth(), HEADER_HEIGHT);
    }

    private void paintHours(Graphics2D g) {
        g.setFont(getFont().deriveFont(Font.PLAIN, 12f));
        for (int minute = geometry.firstMinute(); minute <= geometry.lastMinute(); minute += 30) {
            int y = HEADER_HEIGHT + geometry.yOf(minute);
            if (minute % 60 == 0) {
                g.setColor(HOUR_LINE);
                g.drawLine(HOUR_COLUMN_WIDTH, y, getWidth(), y);
                g.setColor(MUTED_TEXT);
                g.drawString(String.format("%02d:00", minute / 60), 8, y + 4);
            } else {
                g.setColor(HALF_HOUR_LINE);
                g.drawLine(HOUR_COLUMN_WIDTH, y, getWidth(), y);
            }
        }
    }

    private void paintPeriods(Graphics2D g) {
        for (int i = 0; i < model.days().size(); i++) {
            DayOfWeek day = model.days().get(i);
            Optional<WorkPeriod> optional = model.period(day);
            if (optional.isEmpty())
                continue;

            WorkPeriod period = optional.get();
            int x = columnLeft(i) + CARD_INSET;
            int width = columnWidth(i) - 2 * CARD_INSET;
            int duration = geometry.minutesOf(period.getEnd()) - geometry.minutesOf(period.getStart());
            int y = topOf(period);
            int height = Math.max(20, (int) Math.round(duration * geometry.pixelsPerMinute()));

            g.setColor(cardColor());
            g.fillRoundRect(x, y, width, height, 10, 10);
            g.setColor(model.hasError(day) ? ERROR : CARD_TEXT);
            g.setStroke(new BasicStroke(model.hasError(day) ? 2f : 1f));
            g.drawRoundRect(x, y, width, height, 10, 10);

            g.setColor(CARD_TEXT);
            g.setFont(getFont().deriveFont(Font.BOLD, 12f));
            g.drawString(time(period.getStart()) + " – " + time(period.getEnd()), x + 8, y + 17);
            if (height >= 40) {
                g.setFont(getFont().deriveFont(Font.PLAIN, 11f));
                g.drawString(totalHours(period), x + 8, y + 32);
            }
        }
    }

    private Color cardColor() {
        return model.workdayType().orElse(WorkdayType.FULL_TIME) == WorkdayType.FULL_TIME ? FULL_TIME_CARD
                : PART_TIME_CARD;
    }

    private String totalHours(WorkPeriod period) {
        return period.durationHours() + " h";
    }

    private static String time(LocalTime time) {
        return String.format("%02d:%02d", time.getHour(), time.getMinute());
    }

    /**
     * Returns the base width of a day column.
     *
     * @return the width in pixels that the days share, without the pixels left
     *         over by the division.
     */
    int columnWidth() {
        return Math.max(0, getWidth() - 1 - HOUR_COLUMN_WIDTH) / model.days().size();
    }

    /**
     * Returns the width of a day column; the last one takes the pixels left over
     * by the division, so the grid reaches the right edge of the panel.
     *
     * @param index index of the day.
     * @return the width in pixels of the column.
     */
    private int columnWidth(int index) {
        return columnLeft(index + 1) - columnLeft(index);
    }

    private int columnLeft(int index) {
        if (index >= model.days().size())
            return Math.max(HOUR_COLUMN_WIDTH, getWidth() - 1);
        return HOUR_COLUMN_WIDTH + index * columnWidth();
    }

    private Optional<DayOfWeek> dayAt(Point point) {
        if (point.y < HEADER_HEIGHT || point.x < HOUR_COLUMN_WIDTH)
            return Optional.empty();
        int width = columnWidth();
        if (width <= 0)
            return Optional.empty();
        int index = Math.min(model.days().size() - 1, (point.x - HOUR_COLUMN_WIDTH) / width);
        List<DayOfWeek> days = model.days();
        return index >= 0 && index < days.size() ? Optional.of(days.get(index)) : Optional.empty();
    }

    private int minuteAt(Point point) {
        return geometry.minuteAt(point.y - HEADER_HEIGHT);
    }

    private int topOf(WorkPeriod period) {
        return HEADER_HEIGHT + geometry.yOf(geometry.minutesOf(period.getStart()));
    }

    private int bottomOf(WorkPeriod period) {
        return HEADER_HEIGHT + geometry.yOf(geometry.minutesOf(period.getEnd()));
    }

    private boolean isInside(WorkPeriod period, Point point) {
        return point.y >= topOf(period) && point.y <= bottomOf(period);
    }

    private boolean isNearStart(WorkPeriod period, Point point) {
        return Math.abs(point.y - topOf(period)) <= EDGE_MARGIN;
    }

    private boolean isNearEnd(WorkPeriod period, Point point) {
        return Math.abs(point.y - bottomOf(period)) <= EDGE_MARGIN;
    }

    private void createPeriod(DayOfWeek day, int minute) {
        int duration = model.durationMinutes();
        if (duration <= 0) {
            messages.accept(Messages.text("timetable.chooseWorkdayType"));
            return;
        }
        int start = geometry.clampStart(minute, duration);
        WorkPeriod period = new WorkPeriod(0, 0, 0, day, geometry.timeOf(start), geometry.timeOf(start + duration));
        model.put(period);
        mode = DragMode.MOVE;
        draggedDay = day;
        grabOffsetMinutes = minute - start;
        repaint();
    }

    private void drag(WorkPeriod period, int minute) {
        if (mode == DragMode.MOVE) {
            int start = geometry.clampStart(minute - grabOffsetMinutes, model.durationMinutes());
            period.setStart(geometry.timeOf(start));
            period.setEnd(geometry.timeOf(start + model.durationMinutes()));
        } else if (mode == DragMode.RESIZE_START) {
            int end = geometry.minutesOf(period.getEnd());
            period.setStart(geometry.timeOf(geometry.clamp(Math.min(minute, end - geometry.snapMinutes()))));
        } else if (mode == DragMode.RESIZE_END) {
            int start = geometry.minutesOf(period.getStart());
            period.setEnd(geometry.timeOf(geometry.clamp(Math.max(minute, start + geometry.snapMinutes()))));
        } else {
            return;
        }
        model.put(period);
    }

    private void showContextMenu(MouseEvent event) {
        Optional<DayOfWeek> day = dayAt(event.getPoint());
        if (day.isEmpty() || model.period(day.get()).isEmpty())
            return;
        PeriodDialog.show(this, event.getX(), event.getY(), model, day.get());
    }

    private Cursor cursorAt(Point point) {
        Optional<WorkPeriod> period = dayAt(point).flatMap(model::period);
        if (period.isEmpty())
            return Cursor.getDefaultCursor();
        WorkPeriod workPeriod = period.get();
        if (model.isResizable() && (isNearStart(workPeriod, point) || isNearEnd(workPeriod, point)))
            return Cursor.getPredefinedCursor(Cursor.N_RESIZE_CURSOR);
        return Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR);
    }

    /**
     * Mouse handling of the timetable: place, move, resize and edit the periods.
     */
    private final class TimetableMouse extends MouseAdapter {

        @Override
        public void mousePressed(MouseEvent event) {
            if (event.isPopupTrigger()) {
                showContextMenu(event);
                return;
            }
            Optional<DayOfWeek> day = dayAt(event.getPoint());
            if (day.isEmpty())
                return;

            int minute = minuteAt(event.getPoint());
            Optional<WorkPeriod> current = model.period(day.get());
            if (current.isEmpty()) {
                createPeriod(day.get(), minute);
                return;
            }
            WorkPeriod period = current.get();
            if (model.isResizable() && isNearStart(period, event.getPoint())) {
                mode = DragMode.RESIZE_START;
                draggedDay = day.get();
            } else if (model.isResizable() && isNearEnd(period, event.getPoint())) {
                mode = DragMode.RESIZE_END;
                draggedDay = day.get();
            } else if (isInside(period, event.getPoint())) {
                mode = DragMode.MOVE;
                draggedDay = day.get();
                grabOffsetMinutes = minute - geometry.minutesOf(period.getStart());
            }
        }

        @Override
        public void mouseDragged(MouseEvent event) {
            if (mode == DragMode.NONE || draggedDay == null)
                return;
            DayOfWeek day = draggedDay;
            model.period(day).ifPresent(period -> drag(period, minuteAt(event.getPoint())));
        }

        @Override
        public void mouseReleased(MouseEvent event) {
            if (event.isPopupTrigger()) {
                showContextMenu(event);
                return;
            }
            mode = DragMode.NONE;
            draggedDay = null;
            repaint();
        }

        @Override
        public void mouseMoved(MouseEvent event) {
            DayOfWeek day = dayAt(event.getPoint()).orElse(null);
            if (day != hoverDay) {
                hoverDay = day;
                repaint();
            }
            setCursor(cursorAt(event.getPoint()));
        }
    }
}
