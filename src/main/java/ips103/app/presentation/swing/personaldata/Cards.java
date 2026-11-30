package ips103.app.presentation.swing.personaldata;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.util.List;
import java.util.Optional;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.UIManager;

import net.miginfocom.swing.MigLayout;

/**
 * The colours, chips, notices and cards the windows of personal data share, painted
 * by hand as the other windows of the club.
 */
final class Cards {
    private static final Color CARD = Color.WHITE;
    private static final Color CARD_BORDER = new Color(0xD4D2CA);
    private static final Color BOX = new Color(0xF4F3EF);
    private static final Color MUTED = new Color(0x6B6B66);

    /** What a chip or a notice means, which gives its colours. */
    enum Tone {
        /** What only is. */
        NEUTRAL(new Color(0xE9E8E4), new Color(0x5C5B57)),
        /** What explains or is under way. */
        INFO(new Color(0xDCE8FB), new Color(0x1F55B8)),
        /** What holds. */
        SUCCESS(new Color(0xDCEFDC), new Color(0x2E6B2E)),
        /** What someone must act on. */
        WARNING(new Color(0xF8E6CC), new Color(0x8A5A12)),
        /** What cannot be. */
        ERROR(new Color(0xF6D7D3), new Color(0x9B2C22)),
        /** What is the person's own. */
        HIGHLIGHT(new Color(0xE6DEF7), new Color(0x5A3EA6));

        private final Color tint;
        private final Color ink;

        Tone(Color tint, Color ink) {
            this.tint = tint;
            this.ink = ink;
        }
    }

    /** A short text on a tinted background that says what something is. */
    static final class Chip extends JLabel {
        private static final long serialVersionUID = 1L;
        private final Tone tone;

        /**
         * Creates the chip.
         *
         * @param tone what it means.
         * @param text what it says.
         */
        Chip(Tone tone, String text) {
            super(text);
            assert tone != null : "the tone cannot be null";
            this.tone = tone;
            setOpaque(true);
            setBackground(tone.tint);
            setForeground(tone.ink);
            setBorder(BorderFactory.createEmptyBorder(2, 8, 2, 8));
        }

        /** @return what the chip means. */
        Tone tone() {
            return tone;
        }
    }

    /** A tinted strip with a text that wraps, hidden while it says nothing. */
    static final class Banner extends JPanel {
        private static final long serialVersionUID = 1L;
        private final JTextArea message = wrapped("");

        /**
         * Creates a hidden notice.
         *
         * @param tone what it means.
         */
        Banner(Tone tone) {
            super(new MigLayout("insets 8 12 8 12, fillx", "[grow,fill]", "[]"));
            setBackground(tone.tint);
            setBorder(BorderFactory.createLineBorder(tone.ink.brighter()));
            message.setForeground(tone.ink);
            add(message, "growx, wmin 0");
            setVisible(false);
        }

        /**
         * Shows a text, or hides the notice when it is blank.
         *
         * @param text what the notice says.
         */
        void show(String text) {
            message.setText(text);
            setVisible(!text.isBlank());
        }

        /** Hides the notice. */
        void hideNotice() {
            show("");
        }

        /** @return the text shown, empty while hidden. */
        String plainText() {
            return isVisible() ? message.getText() : "";
        }
    }

    /** A column that takes the width of its scroll pane, so the texts in it wrap. */
    static final class Column extends JPanel implements Scrollable {
        private static final long serialVersionUID = 1L;

        /**
         * Creates the column.
         *
         * @param layout how it lays out what it holds.
         */
        Column(LayoutManager layout) {
            super(layout);
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
            return orientation == SwingConstants.VERTICAL ? visible.height : visible.width;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    private Cards() {
    }

    /**
     * A block of a window: a white card with its title and, under it, what it holds.
     *
     * @param title what the block is.
     * @param body  what it holds.
     * @return the card.
     */
    static JPanel section(String title, Component body) {
        JPanel card = new JPanel(new MigLayout("wrap 1, fillx, insets 12", "[grow,fill]", "[]8[]"));
        card.setBackground(CARD);
        card.setBorder(BorderFactory.createLineBorder(CARD_BORDER));
        JLabel heading = new JLabel(title);
        heading.setFont(heading.getFont().deriveFont(Font.BOLD));
        card.add(heading, "growx");
        card.add(body, "growx, wmin 0");
        return card;
    }

    /**
     * Items one under the other in a grey box, or a line that says there is none.
     *
     * @param items     the items.
     * @param emptyText what is said when there is none.
     * @return the box.
     */
    static JComponent column(List<? extends JComponent> items, String emptyText) {
        if (items.isEmpty())
            return muted(emptyText);
        JPanel box = new JPanel(new MigLayout("wrap 1, fillx, insets 8", "[grow,fill]", "[]6"));
        box.setBackground(BOX);
        items.forEach(item -> box.add(item, "growx, wmin 0"));
        return box;
    }

    /**
     * One item of a list: its text, its chips, its buttons and, under them, a detail.
     *
     * @param text    what the item is.
     * @param chips   what it says about it.
     * @param actions buttons to act on it.
     * @param detail  more about it, which wraps; empty when there is none.
     * @return the card of the item.
     */
    static JPanel item(String text, List<? extends JComponent> chips, List<JButton> actions,
            Optional<String> detail) {
        JPanel card = new JPanel(new MigLayout("insets 8 10 8 10, fillx, gap 6 4, hidemode 3", "[grow,fill]", "[]"));
        card.setBackground(CARD);
        card.setBorder(BorderFactory.createLineBorder(CARD_BORDER));
        JPanel line = new JPanel(new MigLayout("insets 0, fillx, gap 6", "", "[]"));
        line.setOpaque(false);
        line.add(wrapped(text), "growx, pushx, wmin 0, aligny center");
        chips.forEach(chip -> line.add(chip, "aligny center"));
        actions.forEach(action -> line.add(action, "aligny center"));
        card.add(line, "growx, wmin 0, wrap");
        detail.ifPresent(more -> {
            JTextArea area = wrapped(more);
            area.setForeground(MUTED);
            card.add(area, "growx, wmin 0");
        });
        return card;
    }

    /**
     * An item without buttons.
     *
     * @param text  what the item is.
     * @param chips what it says about it.
     * @return the card of the item.
     */
    static JPanel item(String text, List<? extends JComponent> chips) {
        return item(text, chips, List.of(), Optional.empty());
    }

    /**
     * A grey text that explains, and wraps.
     *
     * @param text what it says.
     * @return the text.
     */
    static JTextArea hint(String text) {
        JTextArea area = wrapped(text);
        area.setForeground(MUTED);
        return area;
    }

    /**
     * A text that wraps at the width it is given, with the look of a label.
     *
     * @param text what it says.
     * @return the text, which cannot be edited.
     */
    static JTextArea wrapped(String text) {
        JTextArea area = new JTextArea(text);
        area.setEditable(false);
        area.setFocusable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setOpaque(false);
        area.setBorder(BorderFactory.createEmptyBorder());
        area.setFont(UIManager.getFont("Label.font"));
        area.setForeground(UIManager.getColor("Label.foreground"));
        return area;
    }

    private static JLabel muted(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(MUTED);
        return label;
    }
}
