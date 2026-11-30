package ips103.app.presentation.swing.course;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.io.Serial;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.JPanel;
import javax.swing.ToolTipManager;

import ips103.app.domain.entity.Course;
import ips103.app.domain.validation.booking.BookingPolicy;
import ips103.app.presentation.utils.i18n.Messages;

/**
 * Weekly calendar of the courses: a column for each day the club opens and a row
 * for each hour it is open. Each facility has its own color, the courses that
 * meet at the same time stand side by side and the course being created is
 * drawn with a dashed border.
 */
public final class CourseWeekPanel extends JPanel {
    @Serial
    private static final long serialVersionUID = 1L;

    private static final int HEADER = 36;
    private static final int GUTTER = 52;
    private static final Color[] FILLS = { new Color(0xD3E3FD), new Color(0xC4EED0), new Color(0xFDE2B3),
            new Color(0xF6D2E6), new Color(0xE0D7F7), new Color(0xCDEFF2) };
    private static final Color[] BORDERS = { new Color(0x0B57D0), new Color(0x146C2E), new Color(0xA05A00),
            new Color(0xA8336A), new Color(0x6B4FBB), new Color(0x0C7A85) };
    private static final Color PREVIEW_FILL = new Color(0x80, 0x86, 0x8B, 70);
    private static final Color PREVIEW_BORDER = new Color(0x3C4043);
    private static final Color TEXT = new Color(0x1F1F1F);
    private static final Color MUTED = new Color(0x5F6368);
    private static final Color GRID = new Color(0xDADCE0);
    private static final Stroke SOLID = new BasicStroke(1.2f);
    private static final Stroke DASHED = new BasicStroke(1.8f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10f,
            new float[] { 5f, 4f }, 0f);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    /**
     * A course drawn in the calendar, with the texts that name it.
     *
     * @param course   the course.
     * @param name     name to show.
     * @param facility name of its facility.
     * @param coach    name of its coach.
     */
    public record Entry(Course course, String name, String facility, String coach) {
    }

    private record Placed(Rectangle area, Entry entry) {
    }

    private final List<DayOfWeek> days = Arrays.stream(DayOfWeek.values())
            .filter(BookingPolicy.OPEN_DAYS::contains).toList();
    private final List<Placed> placed = new ArrayList<>();
    private LocalDate monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    private List<Entry> entries = List.of();
    private Entry preview;

    /** Creates an empty calendar of the current week. */
    public CourseWeekPanel() {
        setBackground(Color.WHITE);
        setPreferredSize(new Dimension(720, 600));
        ToolTipManager.sharedInstance().registerComponent(this);
    }

    /**
     * Shows the courses of a week.
     *
     * @param monday  first day of the week.
     * @param entries the courses that run some day of it.
     */
    public void showWeek(LocalDate monday, List<Entry> entries) {
        assert monday != null : "the week cannot be null";
        assert entries != null : "the courses cannot be null";

        this.monday = monday;
        this.entries = List.copyOf(entries);
        repaint();
    }

    /**
     * Shows the course being created, or nothing.
     *
     * @param preview the course of the form, {@code null} to show none.
     */
    public void showPreview(Entry preview) {
        this.preview = preview;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            double column = (getWidth() - GUTTER) / (double) days.size();
            double hour = (getHeight() - HEADER - 1) / (double) hours();
            drawGrid(g, column, hour);
            placed.clear();
            for (int i = 0; i < days.size(); i++)
                drawDay(g, dateOf(days.get(i)), GUTTER + i * column, column, hour);
        } finally {
            g.dispose();
        }
    }

    @Override
    public String getToolTipText(MouseEvent event) {
        for (int i = placed.size() - 1; i >= 0; i--) {
            Placed spot = placed.get(i);
            if (spot.area().contains(event.getPoint())) {
                Course course = spot.entry().course();
                return Messages.format("course.week.tooltip", html(spot.entry().name()),
                        html(spot.entry().facility()), html(spot.entry().coach()), timeRange(course),
                        date(course.getStartDate()), date(course.getEndDate()),
                        String.valueOf(course.getCapacity()));
            }
        }
        return null;
    }

    private void drawGrid(Graphics2D g, double column, double hour) {
        Font plain = getFont().deriveFont(Font.PLAIN, 11f);
        Font bold = getFont().deriveFont(Font.BOLD, 12f);
        g.setFont(plain);
        FontMetrics metrics = g.getFontMetrics();
        for (int h = 0; h <= hours(); h++) {
            int y = (int) Math.round(HEADER + h * hour);
            g.setColor(GRID);
            g.drawLine(GUTTER, y, getWidth(), y);
            if (h < hours()) {
                g.setColor(MUTED);
                g.drawString(String.format("%02d:00", firstHour() + h), 8, y + metrics.getAscent() + 2);
            }
        }
        g.setFont(bold);
        FontMetrics boldMetrics = g.getFontMetrics();
        for (int i = 0; i <= days.size(); i++) {
            int x = (int) Math.round(GUTTER + i * column);
            g.setColor(GRID);
            g.drawLine(x, HEADER, x, getHeight());
            if (i < days.size()) {
                String text = dayName(days.get(i)) + " " + dateOf(days.get(i)).format(DAY);
                g.setColor(TEXT);
                g.drawString(text, (int) Math.round(x + (column - boldMetrics.stringWidth(text)) / 2), HEADER - 12);
            }
        }
    }

    private void drawDay(Graphics2D g, LocalDate date, double left, double column, double hour) {
        List<Entry> thatDay = new ArrayList<>(entries.stream().filter(entry -> meetsOn(entry.course(), date)).toList());
        if (preview != null && previewMeetsOn(preview.course(), date))
            thatDay.add(preview);
        thatDay.sort(Comparator.comparingInt((Entry entry) -> start(entry.course())));

        // Each course takes the first lane free when it starts, so those that meet stand side by side.
        Map<Entry, Integer> lanes = new IdentityHashMap<>();
        List<Integer> laneEnds = new ArrayList<>();
        for (Entry entry : thatDay) {
            int lane = 0;
            while (lane < laneEnds.size() && laneEnds.get(lane) > start(entry.course()))
                lane++;
            if (lane == laneEnds.size())
                laneEnds.add(end(entry.course()));
            else
                laneEnds.set(lane, end(entry.course()));
            lanes.put(entry, lane);
        }

        double width = column / Math.max(1, laneEnds.size());
        for (Entry entry : thatDay) {
            Course course = entry.course();
            double top = HEADER + (start(course) / 60.0 - firstHour()) * hour;
            Rectangle area = new Rectangle((int) Math.round(left + lanes.get(entry) * width) + 2,
                    (int) Math.round(top) + 1, (int) Math.round(width) - 4,
                    (int) Math.round(course.getSessionHours() * hour) - 2);
            drawEntry(g, entry, area, entry == preview);
            placed.add(new Placed(area, entry));
        }
    }

    private void drawEntry(Graphics2D g, Entry entry, Rectangle area, boolean isPreview) {
        int color = (int) Math.floorMod(entry.course().getFacilityId(), (long) FILLS.length);
        Shape shape = new RoundRectangle2D.Double(area.x, area.y, area.width, area.height, 8, 8);
        g.setColor(isPreview ? PREVIEW_FILL : FILLS[color]);
        g.fill(shape);
        g.setColor(isPreview ? PREVIEW_BORDER : BORDERS[color]);
        g.setStroke(isPreview ? DASHED : SOLID);
        g.draw(shape);
        g.setStroke(SOLID);

        Shape clip = g.getClip();
        g.clipRect(area.x + 4, area.y + 2, area.width - 8, area.height - 4);
        g.setColor(TEXT);
        g.setFont(getFont().deriveFont(Font.BOLD, 11f));
        int line = g.getFontMetrics().getHeight();
        int y = area.y + 2 + g.getFontMetrics().getAscent();
        g.drawString(entry.name(), area.x + 5, y);
        g.setFont(getFont().deriveFont(Font.PLAIN, 11f));
        g.drawString(timeRange(entry.course()), area.x + 5, y + line);
        g.drawString(Messages.format("course.week.block", entry.facility(),
                String.valueOf(entry.course().getCapacity())), area.x + 5, y + 2 * line);
        g.setClip(clip);
    }

    private LocalDate dateOf(DayOfWeek day) {
        return monday.plusDays(day.getValue() - 1L);
    }

    private static boolean meetsOn(Course course, LocalDate date) {
        return !date.isBefore(course.getStartDate()) && !date.isAfter(course.getEndDate())
                && course.getDays().contains(date.getDayOfWeek());
    }

    /** The course of the form may still lack its dates: then it shows on every week. */
    private static boolean previewMeetsOn(Course course, LocalDate date) {
        return course.getSessionStart() != null && course.getSessionHours() > 0
                && course.getDays().contains(date.getDayOfWeek())
                && (course.getStartDate() == null || !date.isBefore(course.getStartDate()))
                && (course.getEndDate() == null || !date.isAfter(course.getEndDate()));
    }

    private static int firstHour() {
        return BookingPolicy.OPENS.getHour();
    }

    private static int hours() {
        return BookingPolicy.CLOSES.getHour() - firstHour();
    }

    /** Minute of the day the session starts. */
    private static int start(Course course) {
        return course.getSessionStart().toSecondOfDay() / 60;
    }

    /** Minute of the day the session ends. */
    private static int end(Course course) {
        return start(course) + course.getSessionHours() * 60;
    }

    private static String timeRange(Course course) {
        return course.getSessionStart().format(TIME) + " - "
                + course.getSessionStart().plusHours(course.getSessionHours()).format(TIME);
    }

    private static String date(LocalDate date) {
        return date == null ? "-" : date.format(DATE);
    }

    private static String dayName(DayOfWeek day) {
        String name = day.getDisplayName(TextStyle.SHORT, Messages.locale());
        return name.substring(0, 1).toUpperCase(Messages.locale()) + name.substring(1);
    }

    private static String html(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}