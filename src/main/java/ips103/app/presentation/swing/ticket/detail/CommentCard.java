package ips103.app.presentation.swing.ticket.detail;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;

import ips103.app.domain.entity.TicketComment;
import ips103.app.domain.value.TicketCommentType;
import ips103.app.presentation.swing.ticket.TicketTexts;
import net.miginfocom.swing.MigLayout;

/**
 * One message of the conversation of a ticket: who wrote it (with their
 * initials), what kind of message it is when it is not a plain comment
 * (request for details, merged report, resolution), when, and its text.
 */
final class CommentCard extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final int AVATAR = 28;

    /**
     * Creates the card of a comment.
     *
     * @param comment  comment to show.
     * @param author   name of its author.
     * @param fromMe   whether the viewer wrote it, so it says so.
     * @param youLabel text that marks the viewer's own comments.
     */
    CommentCard(TicketComment comment, String author, boolean fromMe, String youLabel) {
        super(new MigLayout("insets 10 0 10 0, fillx", "[" + AVATAR + "!]10[grow,fill]", "[]4[]"));
        setOpaque(false);
        setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(0xECEAE3)));

        add(new Avatar(TicketTexts.initials(author), fromMe), "spany 2, aligny top");

        JPanel header = new JPanel(new MigLayout("insets 0, fillx", "[][]push[]"));
        header.setOpaque(false);
        JLabel name = new JLabel(fromMe ? author + " " + youLabel : author);
        name.setFont(name.getFont().deriveFont(Font.BOLD));
        header.add(name);
        if (comment.getKind() != TicketCommentType.COMMENT)
            header.add(badge(comment.getKind()));
        else
            header.add(new JLabel());
        JLabel when = new JLabel(TicketTexts.dateTime(comment.getCreatedAt()));
        when.setForeground(TicketTexts.MUTED);
        header.add(when);
        add(header, "growx, wrap");

        JTextArea text = new JTextArea(comment.getText());
        text.setEditable(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setOpaque(false);
        text.setBorder(null);
        text.setFont(name.getFont().deriveFont(Font.PLAIN));
        add(text, "growx, wmin 0");
    }

    private static JLabel badge(TicketCommentType kind) {
        JLabel badge = new JLabel(TicketTexts.kind(kind));
        badge.setOpaque(true);
        badge.setFont(badge.getFont().deriveFont(Font.BOLD, badge.getFont().getSize2D() - 1f));
        badge.setBorder(BorderFactory.createEmptyBorder(2, 8, 2, 8));
        switch (kind) {
            case DETAILS_REQUEST -> {
                badge.setBackground(new Color(0xFFF0D6));
                badge.setForeground(new Color(0x7A4300));
            }
            case RESOLUTION -> {
                badge.setBackground(new Color(0xDDEBE2));
                badge.setForeground(new Color(0x1F4A33));
            }
            default -> {
                badge.setBackground(new Color(0xECECE8));
                badge.setForeground(new Color(0x3F3E3A));
            }
        }
        return badge;
    }

    /** Circle with the initials of the author of a comment. */
    private static final class Avatar extends JComponent {
        private static final long serialVersionUID = 1L;
        private final String initials;
        private final boolean mine;

        Avatar(String initials, boolean mine) {
            this.initials = initials;
            this.mine = mine;
            Dimension size = new Dimension(AVATAR, AVATAR);
            setPreferredSize(size);
            setMinimumSize(size);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(mine ? new Color(0xE3EDFA) : new Color(0xECECE8));
            g.fillOval(0, 0, AVATAR, AVATAR);
            g.setColor(mine ? new Color(0x173F75) : new Color(0x3F3E3A));
            g.setFont(getFont().deriveFont(Font.BOLD, 11f));
            FontMetrics metrics = g.getFontMetrics();
            int x = (AVATAR - metrics.stringWidth(initials)) / 2;
            int y = (AVATAR - metrics.getHeight()) / 2 + metrics.getAscent();
            g.drawString(initials, x, y);
            g.dispose();
        }
    }
}