package ips103.app.presentation.swing.facilitymap;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.Serial;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.LongConsumer;
import java.util.stream.Collectors;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;

import ips103.app.presentation.utils.i18n.FacilityNames;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.facilitymap.FacilityMapService.FacilityStaffing;
import ips103.app.service.facilitymap.FacilityMapService.FacilityStatus;
import ips103.app.service.facilitymap.FacilityMapService.FacilityTicket;
import ips103.app.service.facilitymap.FacilityMapService.StaffMember;
import ips103.app.service.facilitymap.FacilityMapService.TeamInfo;
import net.miginfocom.swing.MigLayout;

/**
 * The details of the facility chosen on the map: what it is, whether it is open
 * and whether it can be booked today, its tickets and its team.
 */
final class FacilityDetailsPanel extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:mm");
    private static final Color BORDER = new Color(0xD4D2CA);
    private static final Color MUTED = new Color(0x6B6B66);
    private static final Color OPEN_TINT = new Color(0xDCEFDC);
    private static final Color OPEN_INK = new Color(0x2E6B2E);
    private static final Color CLOSED_TINT = new Color(0xF8E6CC);
    private static final Color CLOSED_INK = new Color(0x8A5A12);
    private static final Color OWN_TINT = new Color(0xE6DEF7);
    private static final Color OWN_INK = new Color(0x5A3EA6);
    private static final Color ERROR_TINT = new Color(0xF6D7D3);
    private static final Color ERROR_INK = new Color(0x9B2C22);

    private final FacilityMapViewModel model;
    private final JPanel body = new JPanel(new MigLayout("wrap 1, fillx, insets 12", "[grow,fill]"));

    private Consumer<FacilityAction> actionHandler = action -> {
    };
    private LongConsumer openTicket = ticketId -> {
    };

    FacilityDetailsPanel(FacilityMapViewModel model) {
        super(new java.awt.BorderLayout());
        this.model = model;
        body.setBackground(Color.WHITE);
        JScrollPane scroll = new JScrollPane(body);
        scroll.setBorder(BorderFactory.createLineBorder(BORDER));
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        add(scroll);
    }

    void setActionHandler(Consumer<FacilityAction> handler) {
        assert handler != null : "the handler cannot be null";
        this.actionHandler = handler;
    }

    void setOpenTicket(LongConsumer handler) {
        assert handler != null : "the handler cannot be null";
        this.openTicket = handler;
    }

    /** Shows the details of the chosen facility, or the hint when none is chosen. */
    void render() {
        body.removeAll();
        Optional<FacilityStatus> chosen = model.chosenStatus();
        if (chosen.isEmpty()) {
            body.add(muted(Messages.text("map.details.empty")), "growx");
        } else {
            show(chosen.get());
        }
        body.revalidate();
        body.repaint();
    }

    private void show(FacilityStatus facility) {
        JLabel title = new JLabel(FacilityNames.of(facility.name()));
        title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
        JPanel head = new JPanel(new MigLayout("insets 0", "[]10[]", "[]"));
        head.setOpaque(false);
        head.add(title);
        head.add(chip(Messages.text(facility.open() ? "map.state.open" : "map.state.closed"),
                facility.open() ? OPEN_TINT : CLOSED_TINT, facility.open() ? OPEN_INK : CLOSED_INK));
        body.add(head, "growx");
        if (!facility.open() && !facility.closedReasons().isEmpty())
            body.add(muted(reasonsText(facility.closedReasons())), "growx, wmin 0");

        JPanel facts = new JPanel(new MigLayout("insets 0, wrap 3, gapy 2", "[grow,fill]12[grow,fill]12[grow,fill]"));
        facts.setOpaque(false);
        fact(facts, "map.details.type", Messages.text("facility.type." + facility.type().name()));
        fact(facts, "map.details.hours", Messages.format("map.details.hoursValue", HOUR.format(facility.opens()),
                HOUR.format(facility.closes())));
        fact(facts, "map.details.capacity", facility.capacity()
                .map(capacity -> Messages.format("map.details.capacityValue", capacity))
                .orElse(Messages.text("map.details.noCapacity")));
        fact(facts, "map.filter.bookable", facility.bookableFrom()
                .map(from -> Messages.format("map.details.bookableFrom", HOUR.format(from.toLocalTime())))
                .orElse(Messages.text("map.details.notBookable")));
        fact(facts, "map.details.bookedNow", facility.placesTaken() == 0 ? Messages.text("map.busy.free")
                : Messages.text("facility.occupancy." + facility.occupancy().name()));
        body.add(facts, "growx, gaptop 8");

        if (!facility.reasons().isEmpty())
            body.add(notice(Messages.format("map.details.whyNot", reasonsText(facility.reasons()))),
                    "growx, wmin 0, gaptop 8");

        JPanel actions = new JPanel(new MigLayout("insets 0", "[]6[]6[]6[]", "[]"));
        actions.setOpaque(false);
        for (FacilityAction action : FacilityAction.values())
            if (model.offers(action, facility)) {
                JButton button = new JButton(Messages.text("map.action." + action.name()));
                button.addActionListener(event -> actionHandler.accept(action));
                actions.add(button);
            }
        if (actions.getComponentCount() > 0)
            body.add(actions, "growx, gaptop 8");

        if (model.showsTickets())
            tickets(facility);
        if (model.showsStaff())
            team(facility);
    }

    private void tickets(FacilityStatus facility) {
        List<FacilityTicket> open = model.ticketsOf(facility.facilityId());
        body.add(section(open.isEmpty() ? Messages.text("map.details.noTickets")
                : Messages.format("map.details.tickets", open.size())), "gaptop 12");
        for (FacilityTicket ticket : open) {
            Set<TicketInvolvement> involvement = model.involvementIn(ticket.ticketId());
            boolean mine = model.canOpen(ticket.ticketId());
            JPanel row = new JPanel(new MigLayout("insets 6, fillx", "[grow,fill]", "[]2[]"));
            row.setBackground(Color.WHITE);
            row.setBorder(BorderFactory.createLineBorder(BORDER));
            JPanel line = new JPanel(new MigLayout("insets 0", "[]8[]", "[]"));
            line.setOpaque(false);
            line.add(new JLabel(Messages.format("map.details.openedOn", DAY.format(ticket.openedOn()))));
            for (TicketInvolvement kind : involvement)
                line.add(chip(Messages.text("map.details.involvement." + kind.name()), OWN_TINT, OWN_INK));
            row.add(line, "wrap");
            row.add(muted(oneLine(ticket.description())), "growx, wmin 0");
            if (mine) {
                row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                row.setToolTipText(Messages.text("map.details.openTicket"));
                row.addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent event) {
                        openTicket.accept(ticket.ticketId());
                    }
                });
            } else {
                row.setToolTipText(Messages.text("map.details.notYours"));
            }
            body.add(row, "growx, wmin 0");
        }
    }

    private void team(FacilityStatus facility) {
        Optional<FacilityStaffing> staffing = model.staffingOf(facility.facilityId());
        if (staffing.isEmpty())
            return;
        Optional<TeamInfo> info = staffing.get().team();
        body.add(section(Messages.text("map.details.team")), "gaptop 12");
        if (info.isEmpty()) {
            body.add(notice(Messages.text("map.details.noTeam")), "growx, wmin 0");
            return;
        }
        long onDuty = info.get().members().stream().filter(StaffMember::onDutyNow).count();
        body.add(muted(Messages.format("map.details.teamName", info.get().name()) + " - "
                + Messages.format("map.details.onDutyCount", onDuty, info.get().members().size())), "growx, wmin 0");
        if (info.get().members().isEmpty())
            body.add(muted(Messages.text("map.details.noMembers")), "growx");
        JPanel members = new JPanel(new MigLayout("wrap 1, fillx, insets 8", "[grow,fill]", "[]4[]"));
        members.setBackground(new Color(0xF3F2EE));
        members.setBorder(BorderFactory.createLineBorder(BORDER));
        for (StaffMember member : info.get().members()) {
            JPanel row = new JPanel(new MigLayout("insets 0, fillx", "[grow,fill][]", "[]"));
            row.setOpaque(false);
            String name = member.fullName() + (member.email().isEmpty() ? "" : " (" + member.email() + ")");
            row.add(new JLabel(name), "wmin 0");
            row.add(chip(Messages.text(member.onDutyNow() ? "map.details.onDuty" : "map.details.offDuty"),
                    member.onDutyNow() ? OPEN_TINT : new Color(0xE9E8E4),
                    member.onDutyNow() ? OPEN_INK : MUTED));
            members.add(row, "growx");
            JLabel load = muted(Messages.format("map.details.load", member.unclosedTickets()));
            members.add(load, "gapleft 2");
        }
        if (!info.get().members().isEmpty())
            body.add(members, "growx");
    }

    private static String reasonsText(List<String> codes) {
        return codes.stream().map(code -> Messages.text("validation." + code)).collect(Collectors.joining(", "));
    }

    private static String oneLine(String text) {
        String line = text.replaceAll("\\s+", " ").strip();
        return line.length() > 120 ? line.substring(0, 117) + "..." : line;
    }

    private static void fact(JPanel facts, String labelKey, String value) {
        JPanel cell = new JPanel(new MigLayout("insets 0, wrap 1, gap 0", "[grow,fill]"));
        cell.setOpaque(false);
        cell.add(muted(Messages.text(labelKey)));
        JLabel text = new JLabel(value);
        text.setFont(text.getFont().deriveFont(Font.BOLD));
        cell.add(text, "wmin 0");
        facts.add(cell, "wmin 0, aligny top");
    }

    private static JLabel section(String text) {
        JLabel label = new JLabel(text);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 14f));
        return label;
    }

    private static JLabel muted(String text) {
        JLabel label = new JLabel("<html>" + escape(text) + "</html>");
        label.setForeground(MUTED);
        return label;
    }

    private static JLabel notice(String text) {
        JLabel label = new JLabel("<html>" + escape(text) + "</html>");
        label.setOpaque(true);
        label.setBackground(ERROR_TINT);
        label.setForeground(ERROR_INK);
        label.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(ERROR_TINT.darker()),
                BorderFactory.createEmptyBorder(6, 8, 6, 8)));
        return label;
    }

    private static JLabel chip(String text, Color tint, Color ink) {
        JLabel label = new JLabel(text);
        label.setOpaque(true);
        label.setBackground(tint);
        label.setForeground(ink);
        label.setBorder(BorderFactory.createEmptyBorder(2, 8, 2, 8));
        return label;
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** Applies the language in use. */
    void retranslate() {
        render();
    }
}
