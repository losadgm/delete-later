package ips103.app.presentation.swing.facilitymap;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.io.Serial;
import java.util.Optional;
import java.util.function.Consumer;

import javax.swing.JPanel;

import ips103.app.presentation.swing.facilitymap.layout.ClubMap;
import ips103.app.presentation.swing.facilitymap.layout.MapFacility;
import ips103.app.presentation.utils.i18n.FacilityNames;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.facilitymap.FacilityMapService.FacilityStatus;

/**
 * The plan of the club with one shape per facility. A shape is tinted by whether
 * the facility is open and hatched when it cannot be booked today; its label says
 * the state and then the bookings. The shape under the pointer can be chosen.
 */
final class FacilityMapCanvas extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;

    private static final Color OPEN = new Color(0x43A047);
    private static final Color CLOSED = new Color(0xE65100);
    private static final Color UNSTAFFED = new Color(0x8D6E63);
    private static final Color IDLE = new Color(0x9E9E9E);
    private static final Color CHOSEN = new Color(0x2F6FDE);
    private static final Color BADGE = new Color(0xC62828);
    private static final Color INK = new Color(0x212121);
    private static final Color MUTED = new Color(0x6B6B66);
    private static final int TINT = 90;
    private static final int FAINT = 30;

    private final FacilityMapViewModel model;
    private Consumer<String> chooseAction = code -> {
    };

    FacilityMapCanvas(FacilityMapViewModel model) {
        this.model = model;
        setOpaque(true);
        setBackground(Color.WHITE);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                codeAt(event.getPoint()).ifPresent(code -> chooseAction.accept(code));
            }
        });
    }

    void setChooseAction(Consumer<String> action) {
        assert action != null : "the action cannot be null";
        this.chooseAction = action;
    }

    private Optional<String> codeAt(Point2D point) {
        ClubMap map = model.map();
        return viewport(map).toCanvas(point).flatMap(map::facilityAt).map(MapFacility::code);
    }

    private MapViewport viewport(ClubMap map) {
        return new MapViewport(map.width(), map.height(), getWidth(), getHeight());
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (getWidth() <= 0 || getHeight() <= 0)
            return;
        ClubMap map = model.map();
        MapViewport viewport = viewport(map);
        Graphics2D g2 = (Graphics2D) graphics.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            AffineTransform previous = g2.getTransform();
            g2.transform(viewport.transform());
            map.background(false).paint(g2, map.width(), map.height());
            for (MapFacility facility : map.facilities())
                paintShape(g2, facility);
            g2.setTransform(previous);
            for (MapFacility facility : map.facilities())
                paintLabel(g2, facility, viewport.toComponent(facility.label()));
        } finally {
            g2.dispose();
        }
    }

    private void paintShape(Graphics2D g2, MapFacility facility) {
        Optional<FacilityStatus> status = model.status(facility.code());
        boolean chosen = model.chosen().filter(facility.code()::equals).isPresent();
        boolean faint = status.isEmpty() || !model.matches(status.get());
        Color colour = colourOf(status);
        Shape shape = facility.area();
        g2.setColor(new Color(colour.getRed(), colour.getGreen(), colour.getBlue(), faint ? FAINT : TINT));
        g2.fill(shape);
        if (!faint && status.isPresent() && !status.get().bookableToday())
            hatch(g2, shape, colour);
        g2.setColor(chosen ? CHOSEN : colour);
        g2.setStroke(new BasicStroke(chosen ? 4f : 2f));
        g2.draw(shape);
    }

    /** Draws diagonal lines inside a shape: what cannot be booked today. */
    private static void hatch(Graphics2D g2, Shape shape, Color colour) {
        java.awt.Shape clip = g2.getClip();
        g2.clip(shape);
        g2.setColor(new Color(colour.getRed(), colour.getGreen(), colour.getBlue(), 120));
        g2.setStroke(new BasicStroke(2f));
        Rectangle2D box = shape.getBounds2D();
        for (double x = box.getMinX() - box.getHeight(); x < box.getMaxX(); x += 14)
            g2.draw(new java.awt.geom.Line2D.Double(x, box.getMaxY(), x + box.getHeight(), box.getMinY()));
        g2.setClip(clip);
    }

    private static Color colourOf(Optional<FacilityStatus> status) {
        if (status.isEmpty())
            return IDLE;
        if (!status.get().staffed())
            return UNSTAFFED;
        return status.get().open() ? OPEN : CLOSED;
    }

    private void paintLabel(Graphics2D g2, MapFacility facility, Point2D at) {
        Optional<FacilityStatus> status = model.status(facility.code());
        boolean faint = status.isEmpty() || !model.matches(status.get());
        String name = status.map(found -> FacilityNames.of(found.name())).orElse(facility.code());
        String state = status.map(found -> Messages.text(found.open() ? "map.state.open" : "map.state.closed"))
                .orElse("");
        String bookings = status.map(this::bookingsText).orElse("");
        int tickets = status.map(found -> model.ticketsOf(found.facilityId()).size()).orElse(0);

        Font bold = getFont().deriveFont(Font.BOLD, 12f);
        Font plain = getFont().deriveFont(Font.PLAIN, 11f);
        FontMetrics boldMetrics = g2.getFontMetrics(bold);
        FontMetrics plainMetrics = g2.getFontMetrics(plain);
        int width = Math.max(boldMetrics.stringWidth(name), Math.max(plainMetrics.stringWidth(state),
                plainMetrics.stringWidth(bookings))) + 18;
        int height = 52;
        int x = (int) Math.round(at.getX() - width / 2.0);
        int y = (int) Math.round(at.getY() - height / 2.0);
        int alpha = faint ? 120 : 235;
        g2.setColor(new Color(255, 255, 255, alpha));
        g2.fillRoundRect(x, y, width, height, 10, 10);
        g2.setColor(new Color(0xD4, 0xD2, 0xCA, alpha));
        g2.setStroke(new BasicStroke(1f));
        g2.drawRoundRect(x, y, width, height, 10, 10);
        g2.setColor(faint ? MUTED : INK);
        g2.setFont(bold);
        g2.drawString(name, x + (width - boldMetrics.stringWidth(name)) / 2, y + 17);
        g2.setFont(plain);
        g2.drawString(state, x + (width - plainMetrics.stringWidth(state)) / 2, y + 32);
        g2.setColor(MUTED);
        g2.drawString(bookings, x + (width - plainMetrics.stringWidth(bookings)) / 2, y + 46);
        if (tickets > 0 && !faint) {
            g2.setColor(BADGE);
            g2.fillOval(x + width - 11, y - 8, 18, 18);
            g2.setColor(Color.WHITE);
            g2.setFont(bold);
            String count = String.valueOf(tickets);
            g2.drawString(count, x + width - 2 - g2.getFontMetrics().stringWidth(count) / 2, y + 5);
        }
    }

    /** The second line of a label: the bookings of today, apart from the state. */
    private String bookingsText(FacilityStatus status) {
        if (!status.staffed())
            return Messages.text("map.bookable.no");
        return status.bookableFrom()
                .map(from -> Messages.format("map.bookable.from", String.format("%02d:00", from.getHour())))
                .orElse(Messages.text("map.bookable.no"));
    }

    /** @return the rectangle the plan occupies, so a test can click inside it. */
    Rectangle2D planBounds() {
        ClubMap map = model.map();
        return viewport(map).transform()
                .createTransformedShape(new Rectangle2D.Double(0, 0, map.width(), map.height())).getBounds2D();
    }
}
