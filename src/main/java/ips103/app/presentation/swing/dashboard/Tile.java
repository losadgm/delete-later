package ips103.app.presentation.swing.dashboard;

import java.awt.Color;
import java.awt.Font;
import java.util.Optional;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;

import net.miginfocom.swing.MigLayout;

/** One headline figure of the club: what it is, the figure, a detail and how it changed. */
final class Tile extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final Color CARD_BORDER = new Color(0xD4D2CA);
    private static final Color MUTED = new Color(0x6B6B66);

    private final JLabel caption = new JLabel();
    private final JLabel figure = new JLabel(" ");
    private final JLabel detail = new JLabel(" ");
    private final JLabel change = new JLabel();
    private final JLabel against = new JLabel();
    private Trend.Tone tone = Trend.Tone.NEUTRAL;

    /** Creates the tile without a figure. */
    Tile() {
        super(new MigLayout("wrap 1, fillx, insets 12, hidemode 3", "[grow,fill]", "[]4[]2[]8[]"));
        setBackground(Color.WHITE);
        setBorder(BorderFactory.createLineBorder(CARD_BORDER));
        caption.setForeground(MUTED);
        figure.setFont(figure.getFont().deriveFont(Font.BOLD, 24f));
        detail.setForeground(MUTED);
        against.setForeground(MUTED);
        change.setOpaque(true);
        change.setBorder(BorderFactory.createEmptyBorder(2, 8, 2, 8));
        change.setVisible(false);
        JPanel trend = new JPanel(new MigLayout("insets 0, hidemode 3", "[]8[grow]", "[]"));
        trend.setOpaque(false);
        trend.add(change);
        trend.add(against, "wmin 0");
        add(caption, "wmin 0");
        add(figure, "wmin 0");
        add(detail, "wmin 0");
        add(trend, "growx");
    }

    /** @param text what the figure is. */
    void setCaption(String text) {
        caption.setText(text);
    }

    /**
     * Shows a figure.
     *
     * @param value      the figure, written.
     * @param detailText what it is made of, written.
     */
    void show(String value, String detailText) {
        figure.setText(value);
        detail.setText(detailText);
    }

    /**
     * Shows how the figure changed.
     *
     * @param trend       the change and what it means.
     * @param againstText what it is compared with.
     */
    void showChange(Trend trend, String againstText) {
        tone = trend.tone();
        change.setText(trend.change());
        change.setBackground(tone.tint());
        change.setForeground(tone.ink());
        change.setVisible(true);
        against.setText(againstText);
    }

    /** @return the figure shown. */
    String figure() {
        return figure.getText();
    }

    /** @return the change shown, empty while there is none. */
    Optional<String> change() {
        return change.isVisible() ? Optional.of(change.getText()) : Optional.empty();
    }

    /** @return what the change shown means. */
    Trend.Tone changeTone() {
        return tone;
    }
}
