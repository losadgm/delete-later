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
import java.util.function.DoubleFunction;

import javax.swing.JComponent;
import javax.swing.ToolTipManager;

/**
 * Vertical bars, one per day, with the highest value written on the left and the
 * value compared drawn pale behind each bar.
 */
final class BarChart extends JComponent {
    private static final long serialVersionUID = 1L;
    private static final Color BAR = new Color(0x2F6FDE);
    private static final Color BEFORE = new Color(0xC9D9F5);
    private static final Color LINE = new Color(0xD4D2CA);
    private static final Color TEXT = new Color(0x6B6B66);
    private static final int GAP = 6;
    private static final int BAR_GAP = 2;
    private static final int MINIMUM_HEIGHT = 160;

    /**
     * One bar.
     *
     * @param label   text written under it.
     * @param value   its height, zero or more.
     * @param before  the value it is compared with, drawn pale behind it; empty when none.
     * @param tooltip what the pointer over it shows.
     */
    record Bar(String label, double value, OptionalDouble before, String tooltip) {

        /** Checks the bar. */
        Bar {
            assert label != null && before != null && tooltip != null : "a bar needs a label and a tooltip";
            assert value >= 0 && before.orElse(0) >= 0 : "a bar cannot be negative";
        }
    }

    private transient List<Bar> bars = List.of();
    private transient DoubleFunction<String> scaleText;

    /**
     * Creates the chart without bars.
     *
     * @param scaleText writes a value of the scale, such as an amount.
     */
    BarChart(DoubleFunction<String> scaleText) {
        assert scaleText != null : "the chart needs to write its scale";
        this.scaleText = scaleText;
        ToolTipManager.sharedInstance().registerComponent(this);
    }

    /**
     * Shows other bars.
     *
     * @param newBars the bars, from left to right.
     */
    void setBars(List<Bar> newBars) {
        bars = List.copyOf(newBars);
        repaint();
    }

    /** @param text writes a value of the scale, for bars that measure something else. */
    void setScaleText(DoubleFunction<String> text) {
        assert text != null : "the chart needs to write its scale";
        scaleText = text;
        repaint();
    }

    /** @return the bars shown, from left to right. */
    List<Bar> bars() {
        return bars;
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(360, MINIMUM_HEIGHT);
    }

    @Override
    public String getToolTipText(MouseEvent event) {
        int index = indexAt(event.getX());
        return index < 0 ? null : bars.get(index).tooltip();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g2 = (Graphics2D) graphics.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        FontMetrics metrics = g2.getFontMetrics();
        double maximum = maximum();
        int left = left(metrics);
        int top = metrics.getAscent() / 2;
        int bottom = getHeight() - metrics.getHeight() - GAP;
        int height = Math.max(0, bottom - top);

        g2.setColor(TEXT);
        g2.drawString(scaleText.apply(maximum), 0, top + metrics.getAscent() / 2);
        g2.drawString(scaleText.apply(0), 0, bottom + metrics.getAscent() / 2);
        g2.setColor(LINE);
        g2.drawLine(left, top, getWidth(), top);
        g2.drawLine(left, bottom, getWidth(), bottom);

        if (!bars.isEmpty()) {
            double column = (getWidth() - left) / (double) bars.size();
            int every = Math.max(1, (int) Math.ceil(widestLabel(metrics) / Math.max(1, column)));
            for (int index = 0; index < bars.size(); index++) {
                Bar bar = bars.get(index);
                int x = left + (int) Math.round(index * column) + BAR_GAP;
                int width = Math.max(1, (int) Math.round(column) - 2 * BAR_GAP);
                bar.before().ifPresent(before -> {
                    g2.setColor(BEFORE);
                    int beforeHeight = (int) Math.round(height * before / maximum);
                    g2.fillRect(x, bottom - beforeHeight, width, beforeHeight);
                });
                int barWidth = bar.before().isPresent() ? Math.max(1, width * 2 / 3) : width;
                int barHeight = (int) Math.round(height * bar.value() / maximum);
                g2.setColor(BAR);
                g2.fillRect(x + (width - barWidth) / 2, bottom - barHeight, barWidth, barHeight);
                if (index % every == 0) {
                    g2.setColor(TEXT);
                    int labelX = x + (width - metrics.stringWidth(bar.label())) / 2;
                    g2.drawString(bar.label(), labelX, bottom + GAP + metrics.getAscent());
                }
            }
        }
        g2.dispose();
    }

    /** The bar under the pointer, or -1 when there is none. */
    private int indexAt(int x) {
        int left = left(getFontMetrics(getFont()));
        if (bars.isEmpty() || x < left)
            return -1;
        int index = (int) ((x - left) / ((getWidth() - left) / (double) bars.size()));
        return index < bars.size() ? index : -1;
    }

    /** Where the bars start, once the scale has its room. */
    private int left(FontMetrics metrics) {
        return Math.max(metrics.stringWidth(scaleText.apply(maximum())), metrics.stringWidth(scaleText.apply(0)))
                + GAP;
    }

    /** The tallest value, compared ones included, or one when there is none, so the scale has a height. */
    private double maximum() {
        double highest = bars.stream()
                .mapToDouble(bar -> Math.max(bar.value(), bar.before().orElse(0))).max().orElse(0);
        return highest > 0 ? highest : 1;
    }

    private int widestLabel(FontMetrics metrics) {
        return bars.stream().mapToInt(bar -> metrics.stringWidth(bar.label())).max().orElse(0) + GAP;
    }
}
