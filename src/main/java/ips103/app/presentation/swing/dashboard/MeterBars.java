package ips103.app.presentation.swing.dashboard;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.OptionalDouble;

import javax.swing.JComponent;
import javax.swing.ToolTipManager;

/**
 * One row per facility: its name, a bar filled as far as its share and the share
 * written; the share compared is a thin line under the bar.
 */
final class MeterBars extends JComponent {
    private static final long serialVersionUID = 1L;
    private static final Color TRACK = new Color(0xE9E8E4);
    private static final Color FILL = new Color(0x2E8B57);
    private static final Color BEFORE = new Color(0x9C9A92);
    private static final Color TEXT = new Color(0x3C3B37);
    private static final int ROW_HEIGHT = 32;
    private static final int TRACK_HEIGHT = 10;
    private static final int BEFORE_HEIGHT = 3;
    private static final int GAP = 10;
    private static final int MAXIMUM_LABEL_WIDTH = 180;

    /**
     * One meter.
     *
     * @param label     name of what it measures.
     * @param share     how full it is, from 0 to 1.
     * @param before    the share it is compared with, empty when none.
     * @param valueText the share, written.
     * @param tooltip   what the pointer over it shows.
     */
    record Meter(String label, double share, OptionalDouble before, String valueText, String tooltip) {

        /** Checks the meter. */
        Meter {
            assert label != null && before != null && valueText != null && tooltip != null
                    : "a meter needs its texts";
        }
    }

    private transient List<Meter> meters = List.of();

    /** Creates the meters, empty. */
    MeterBars() {
        ToolTipManager.sharedInstance().registerComponent(this);
    }

    /**
     * Shows other meters.
     *
     * @param newMeters the meters, from top to bottom.
     */
    void setMeters(List<Meter> newMeters) {
        meters = List.copyOf(newMeters);
        revalidate();
        repaint();
    }

    /** @return the meters shown, from top to bottom. */
    List<Meter> meters() {
        return meters;
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(360, Math.max(1, meters.size()) * ROW_HEIGHT);
    }

    @Override
    public String getToolTipText(MouseEvent event) {
        int index = event.getY() / ROW_HEIGHT;
        return index >= 0 && index < meters.size() ? meters.get(index).tooltip() : null;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g2 = (Graphics2D) graphics.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        FontMetrics metrics = g2.getFontMetrics();
        int labelWidth = Math.min(MAXIMUM_LABEL_WIDTH,
                meters.stream().mapToInt(meter -> metrics.stringWidth(meter.label())).max().orElse(0));
        int valueWidth = meters.stream().mapToInt(meter -> metrics.stringWidth(meter.valueText())).max().orElse(0);
        int trackX = labelWidth + GAP;
        int trackWidth = Math.max(0, getWidth() - trackX - GAP - valueWidth);
        for (int index = 0; index < meters.size(); index++) {
            Meter meter = meters.get(index);
            int top = index * ROW_HEIGHT;
            int baseline = top + (ROW_HEIGHT + metrics.getAscent() - metrics.getDescent()) / 2;
            int trackY = top + (ROW_HEIGHT - TRACK_HEIGHT) / 2;
            Graphics2D label = (Graphics2D) g2.create(0, top, labelWidth, ROW_HEIGHT);
            label.setColor(TEXT);
            label.drawString(meter.label(), 0, baseline - top);
            label.dispose();
            g2.setColor(TRACK);
            g2.fillRect(trackX, trackY, trackWidth, TRACK_HEIGHT);
            g2.setColor(FILL);
            g2.fillRect(trackX, trackY, (int) Math.round(trackWidth * clamp(meter.share())), TRACK_HEIGHT);
            meter.before().ifPresent(before -> {
                g2.setColor(BEFORE);
                g2.fillRect(trackX, trackY + TRACK_HEIGHT + 2, (int) Math.round(trackWidth * clamp(before)),
                        BEFORE_HEIGHT);
            });
            g2.setColor(TEXT);
            g2.drawString(meter.valueText(), trackX + trackWidth + GAP, baseline);
        }
        g2.dispose();
    }

    private static double clamp(double share) {
        return Math.max(0, Math.min(1, share));
    }
}
