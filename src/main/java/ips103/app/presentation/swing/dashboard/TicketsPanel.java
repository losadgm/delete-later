package ips103.app.presentation.swing.dashboard;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.LongConsumer;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import ips103.app.domain.value.TicketStatus;
import ips103.app.presentation.swing.facilitymap.TicketInvolvement;
import ips103.app.presentation.swing.ticket.TicketTexts;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.dashboard.ClubDashboardService.TicketStats;
import net.miginfocom.swing.MigLayout;

/**
 * The tickets of the club: on the left, the ones opened and closed in the range and
 * the ones unresolved now; on the right, the list of the ones waiting to be resolved.
 */
final class TicketsPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final Color CARD_BORDER = new Color(0xD4D2CA);
    private static final Color ROW = new Color(0xF6F5F2);
    private static final Color ACCENT = new Color(0x2F6FDE);
    private static final Color MUTED = new Color(0x6B6B66);
    private static final Color OWN_TINT = new Color(0xE6DEF7);
    private static final Color OWN_INK = new Color(0x5A3EA6);

    private final JLabel title = new JLabel();
    private final JPanel summary = new JPanel(new MigLayout("wrap 2, fillx, insets 0", "[grow,fill]12[right]", "[]"));
    private final JLabel pendingTitle = new JLabel();
    private final JPanel pending = new JPanel(new MigLayout("wrap 1, fillx, insets 0", "[grow,fill]", "[]6"));
    private transient LongConsumer openAction = ticketId -> {
    };
    private transient Optional<TicketStats> stats = Optional.empty();
    private transient List<PendingTicket> tickets = List.of();

    /** Creates the panel, empty. */
    TicketsPanel() {
        super(new MigLayout("insets 12, fill", "[300!]24[grow,fill]", "[]8[]"));
        setBackground(Color.WHITE);
        setBorder(BorderFactory.createLineBorder(CARD_BORDER));
        summary.setOpaque(false);
        pending.setOpaque(false);
        title.setFont(title.getFont().deriveFont(Font.BOLD));
        pendingTitle.setFont(pendingTitle.getFont().deriveFont(Font.BOLD));
        add(title, "growx");
        add(pendingTitle, "growx, wrap");
        add(summary, "growx, aligny top");
        add(pending, "growx, wmin 0, aligny top");
        retranslate();
    }

    /**
     * Connects what a click on a ticket of the list does.
     *
     * @param action receives the id of the ticket.
     */
    void setOpenAction(LongConsumer action) {
        assert action != null : "the action cannot be null";
        openAction = action;
    }

    /**
     * Shows the counts of the tickets.
     *
     * @param newStats the tickets opened, closed and unresolved.
     */
    void showStats(TicketStats newStats) {
        stats = Optional.of(newStats);
        renderSummary();
    }

    /**
     * Shows the tickets waiting to be resolved.
     *
     * @param newTickets the tickets, in the order they are listed.
     */
    void showPending(List<PendingTicket> newTickets) {
        tickets = List.copyOf(newTickets);
        renderPending();
    }

    /** Applies the language in use. */
    void retranslate() {
        title.setText(Messages.text("dashboard.tickets.title"));
        pendingTitle.setText(Messages.text("dashboard.tickets.pending"));
        renderSummary();
        renderPending();
    }

    private void renderSummary() {
        summary.removeAll();
        stats.ifPresent(counts -> {
            row(new JLabel(Messages.text("dashboard.tickets.opened")), counts.opened());
            row(new JLabel(Messages.text("dashboard.tickets.closed")), counts.closed());
            group("dashboard.tickets.byType", counts.openedByType(), type -> new JLabel(TicketTexts.type(type)));
            group("dashboard.tickets.unresolved", counts.unresolvedByStatus(), TicketsPanel::statusChip);
        });
        summary.revalidate();
        summary.repaint();
    }

    /** A heading, then one row per key with its count. */
    private <K> void group(String headingKey, Map<K, Integer> counts, Function<K, JLabel> nameOf) {
        JLabel heading = new JLabel(Messages.text(headingKey));
        heading.setForeground(MUTED);
        summary.add(heading, "span 2, gaptop 8");
        counts.forEach((key, count) -> row(nameOf.apply(key), count));
    }

    private void row(JLabel name, int count) {
        // A chip keeps its own width: stretched along the column it reads as a bar.
        summary.add(name, name.isOpaque() ? "aligny center, w pref!" : "aligny center, wmin 0");
        JLabel figure = new JLabel(String.valueOf(count));
        figure.setFont(figure.getFont().deriveFont(Font.BOLD));
        summary.add(figure, "aligny center");
    }

    private void renderPending() {
        pending.removeAll();
        if (tickets.isEmpty()) {
            JLabel none = new JLabel(Messages.text("dashboard.tickets.none"));
            none.setForeground(MUTED);
            pending.add(none, "growx");
        }
        tickets.forEach(ticket -> pending.add(cardOf(ticket), "growx, wmin 0"));
        pending.revalidate();
        pending.repaint();
    }

    /**
     * A ticket as a row. One the person takes part in says which part, ends in an
     * arrow and opens on a click; any other says why it does not.
     */
    private JPanel cardOf(PendingTicket ticket) {
        JPanel card = new JPanel(new MigLayout("insets 6 10 6 10, fillx, gap 8", "", "[]"));
        card.setBackground(ROW);
        card.setBorder(BorderFactory.createLineBorder(CARD_BORDER));
        String text = Messages.format("dashboard.tickets.item", TicketTexts.reference(ticket.ticketId()),
                ticket.facility(), TicketTexts.type(ticket.type()), DashboardTexts.day(ticket.openedOn()));
        JLabel line = new JLabel(text);
        card.add(line, "growx, pushx, wmin 0, aligny center");
        for (TicketInvolvement part : ticket.involvement())
            card.add(chip(new JLabel(Messages.text("map.details.involvement." + part.name())), OWN_TINT, OWN_INK),
                    "aligny center");
        card.add(statusChip(ticket.status()), "aligny center");
        if (ticket.opens()) {
            JLabel arrow = new JLabel(">");
            arrow.setForeground(ACCENT);
            card.add(arrow, "aligny center");
            tooltip(card, Messages.text("map.details.openTicket"));
            card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            card.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent event) {
                    openAction.accept(ticket.ticketId());
                }

                @Override
                public void mouseEntered(MouseEvent event) {
                    card.setBorder(BorderFactory.createLineBorder(ACCENT));
                }

                @Override
                public void mouseExited(MouseEvent event) {
                    card.setBorder(BorderFactory.createLineBorder(CARD_BORDER));
                }
            });
        } else {
            tooltip(card, Messages.text("map.details.notYours"));
        }
        return card;
    }

    /** The same tooltip on the card and on everything in it, so it shows wherever the pointer is. */
    private static void tooltip(JComponent card, String text) {
        card.setToolTipText(text);
        for (var child : card.getComponents())
            if (child instanceof JComponent component)
                component.setToolTipText(text);
    }

    private static JLabel statusChip(TicketStatus status) {
        return chip(new JLabel(TicketTexts.status(status)), TicketTexts.statusBackground(status),
                TicketTexts.statusColor(status));
    }

    private static JLabel chip(JLabel label, Color tint, Color ink) {
        label.setOpaque(true);
        label.setBackground(tint);
        label.setForeground(ink);
        label.setBorder(BorderFactory.createEmptyBorder(2, 8, 2, 8));
        return label;
    }
}
