package ips103.app.presentation.swing.ticket.admin;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

import ips103.app.domain.entity.Ticket;
import ips103.app.domain.value.TicketStatus;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.swing.core.ViewMenu;
import ips103.app.presentation.swing.ticket.TicketTexts;
import ips103.app.presentation.swing.ticket.detail.TicketDetailPanel;
import ips103.app.presentation.utils.i18n.Messages;
import net.miginfocom.swing.MigLayout;

/**
 * Window of the administrator with the most recently created tickets that are
 * not closed, of every facility: it loads more of them on demand, and shows
 * the detail of the selected one on the right side of the window (the window
 * splits in two), reassigns it or changes its status.
 */
public class LatestTicketsView extends JFrame {
    private static final long serialVersionUID = 1L;
    private static final int ROW_HEIGHT = 32;
    private static final int DEFAULT_WIDTH = 1120;
    private static final int DEFAULT_HEIGHT = 720;
    /** Size of the buttons, the same height as the main buttons of the other windows. */
    private static final String BUTTON = "sg actions, h 36!, wmin 130";
    /** Part of the width the table keeps when the detail is shown (half). */
    private static final double TABLE_SHARE = 0.5;

    private final LatestTicketsViewModel model;
    private final ViewMenu viewMenu;
    private final JMenu ticketsMenu = new JMenu();
    private final JMenuItem refreshItem = new JMenuItem();

    private final JLabel titleLabel = new JLabel();
    private final JLabel subtitleLabel = new JLabel();
    private final JButton detailsButton = new JButton();
    private final JButton statusButton = new JButton();
    private final JButton reassignButton = new JButton();

    private final LatestTicketsTableModel tableModel = new LatestTicketsTableModel();
    private final JTable table = new JTable(tableModel);
    private final JScrollPane tableScroll = new JScrollPane(table);

    /** Middle of the window: only the table, or the table and the detail side by side. */
    private final JPanel center = new JPanel(new BorderLayout());
    /** Split with the table on the left and the detail on the right; null while there is no detail. */
    private JSplitPane split;
    /** Detail shown on the right; null while there is none. */
    private TicketDetailPanel detail;

    private final JLabel emptyLabel = new JLabel(" ");
    private final JLabel sortHint = new JLabel();
    private final JLabel countLabel = new JLabel(" ");
    private final JButton moreButton = new JButton();
    private final JLabel updatedLabel = new JLabel(" ");
    private final JButton refreshButton = new JButton();

    private Runnable refreshAction = () -> {
    };
    private Runnable moreAction = () -> {
    };
    private Consumer<Ticket> openAction = ticket -> {
    };
    private Consumer<Ticket> selectionAction = ticket -> {
    };
    private Consumer<Ticket> statusAction = ticket -> {
    };
    private Consumer<Ticket> reassignAction = ticket -> {
    };

    /**
     * Creates the window.
     *
     * @param chain chain of views the window belongs to.
     * @param model state of the window.
     */
    public LatestTicketsView(ViewChain chain, LatestTicketsViewModel model) {
        assert chain != null : "the chain cannot be null";
        assert model != null : "model cannot be null";

        this.model = model;
        this.viewMenu = new ViewMenu(chain);
        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 20f));
        subtitleLabel.setForeground(TicketTexts.MUTED);
        sortHint.setForeground(TicketTexts.MUTED);
        countLabel.setForeground(TicketTexts.MUTED);
        updatedLabel.setForeground(TicketTexts.MUTED);
        emptyLabel.setForeground(TicketTexts.MUTED);

        configureTable();
        wireActions();

        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setJMenuBar(menuBar());
        setContentPane(content());
        setSize(DEFAULT_WIDTH, DEFAULT_HEIGHT);
        setLocationRelativeTo(null);
        getRootPane().setDefaultButton(detailsButton);
        model.addListener(this::refresh);
        retranslate();
    }

    /**
     * Shows the window, at full screen. The window must be shown before it is
     * maximized, so it keeps a size of its own to come back to.
     */
    public void openMaximized() {
        setVisible(true);
        setExtendedState(JFrame.MAXIMIZED_BOTH);
    }

    /** Applies the texts of the language in use. */
    public void retranslate() {
        setTitle(Messages.text("window.title.latestTickets"));
        viewMenu.retranslate();
        TicketTexts.label(ticketsMenu, Messages.text("ticket.list.menu"));
        TicketTexts.label(refreshItem, Messages.text("ticket.list.refresh"));
        titleLabel.setText(Messages.text("window.title.latestTickets"));
        subtitleLabel.setText(Messages.text("ticket.latest.subtitle"));
        sortHint.setText(Messages.text("ticket.latest.sorted"));
        TicketTexts.label(detailsButton, Messages.text("ticket.list.viewDetails"));
        TicketTexts.label(statusButton, Messages.text("ticket.latest.changeStatus"));
        TicketTexts.label(reassignButton, Messages.text("ticket.latest.reassign"));
        TicketTexts.label(moreButton, Messages.text("ticket.latest.more"));
        TicketTexts.label(refreshButton, Messages.text("ticket.list.refresh"));
        for (int column = 0; column < table.getColumnModel().getColumnCount(); column++)
            table.getColumnModel().getColumn(column).setHeaderValue(tableModel.getColumnName(column));
        table.getTableHeader().repaint();
        if (detail != null)
            detail.retranslate();
        refresh();
        revalidate();
        repaint();
    }

    /** @param action action that loads the tickets again. */
    public void setRefreshAction(Runnable action) {
        assert action != null : "the action cannot be null";
        this.refreshAction = action;
    }

    /** @param action action that loads more tickets. */
    public void setMoreAction(Runnable action) {
        assert action != null : "the action cannot be null";
        this.moreAction = action;
    }

    /** @param action action that shows the detail of a ticket. */
    public void setOpenAction(Consumer<Ticket> action) {
        assert action != null : "the action cannot be null";
        this.openAction = action;
    }

    /** @param action action run each time another ticket is selected in the table. */
    public void setSelectionAction(Consumer<Ticket> action) {
        assert action != null : "the action cannot be null";
        this.selectionAction = action;
    }

    /** @param action action that changes the status of a ticket. */
    public void setStatusAction(Consumer<Ticket> action) {
        assert action != null : "the action cannot be null";
        this.statusAction = action;
    }

    /** @param action action that reassigns a ticket. */
    public void setReassignAction(Consumer<Ticket> action) {
        assert action != null : "the action cannot be null";
        this.reassignAction = action;
    }

    /**
     * Splits the window in two: the table stays on the left and the detail of a
     * ticket is shown on the right. If a detail was already shown, the new one
     * takes its place and the split keeps its size.
     *
     * @param panel detail of the ticket to show.
     */
    public void showDetail(TicketDetailPanel panel) {
        assert panel != null : "the panel cannot be null";

        if (split != null) {
            split.setRightComponent(panel);
        } else {
            split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, tableScroll, panel);
            split.setResizeWeight(TABLE_SHARE);
            split.setContinuousLayout(true);
            split.setBorder(BorderFactory.createEmptyBorder());
            center.removeAll();
            center.add(split, BorderLayout.CENTER);
            JSplitPane shown = split;
            // The divider can only be placed in the middle once the split has a size.
            SwingUtilities.invokeLater(() -> shown.setDividerLocation(TABLE_SHARE));
        }
        detail = panel;
        center.revalidate();
        center.repaint();
    }

    /** Hides the detail: the table takes the whole window again. */
    public void hideDetail() {
        if (split == null)
            return;
        split = null;
        detail = null;
        center.removeAll();
        center.add(tableScroll, BorderLayout.CENTER);
        center.revalidate();
        center.repaint();
        table.requestFocusInWindow();
    }

    /** @return whether the detail of a ticket is shown on the right. */
    public boolean isDetailShown() {
        return detail != null;
    }

    /**
     * Asks the administrator who takes a ticket, among the active employees.
     *
     * @param ticket ticket to reassign.
     * @return the id of the chosen employee, empty if the administrator
     *         cancelled.
     */
    public Optional<Long> chooseAssignee(Ticket ticket) {
        assert ticket != null : "ticket cannot be null";

        List<Long> ids = new ArrayList<>(model.employeeNames().keySet());
        ids.sort(Comparator.comparing(model::employeeName, String.CASE_INSENSITIVE_ORDER));
        JComboBox<Long> choices = new JComboBox<>(ids.toArray(Long[]::new));
        choices.setRenderer(new Labeled<Long>(id -> id == null ? "" : model.employeeName(id)));
        if (ticket.getAssigneeId() != null)
            choices.setSelectedItem(ticket.getAssigneeId());

        String current = ticket.getAssigneeId() == null ? Messages.text("ticket.list.notAssigned")
                : model.employeeName(ticket.getAssigneeId());
        JLabel choicesLabel = new JLabel();
        TicketTexts.label(choicesLabel, Messages.text("ticket.reassign.label"), choices);
        JPanel panel = new JPanel(new MigLayout("insets 0, wrap 1", "[grow,fill]", "[]12[]4[]"));
        panel.add(new JLabel(Messages.format("ticket.reassign.current", current)));
        panel.add(choicesLabel);
        panel.add(choices, "w 320!");

        int answer = JOptionPane.showConfirmDialog(this, panel,
                Messages.format("ticket.reassign.title", TicketTexts.reference(ticket.getId())),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (answer != JOptionPane.OK_OPTION || choices.getSelectedItem() == null)
            return Optional.empty();
        return Optional.of((Long) choices.getSelectedItem());
    }

    /**
     * Asks the administrator for the new status of a ticket.
     *
     * @param ticket ticket whose status changes.
     * @return the chosen status, empty if the administrator cancelled.
     */
    public Optional<TicketStatus> chooseStatus(Ticket ticket) {
        assert ticket != null : "ticket cannot be null";

        JComboBox<TicketStatus> choices = new JComboBox<>(TicketStatus.values());
        choices.setRenderer(new Labeled<TicketStatus>(status -> status == null ? "" : TicketTexts.status(status)));
        choices.setSelectedItem(ticket.getStatus());

        JLabel choicesLabel = new JLabel();
        TicketTexts.label(choicesLabel, Messages.text("ticket.status.label"), choices);
        JLabel hint = new JLabel("<html>" + Messages.text("ticket.status.openHint") + "</html>");
        hint.setForeground(TicketTexts.MUTED);
        JPanel panel = new JPanel(new MigLayout("insets 0, wrap 1", "[grow,fill]", "[]12[]4[]8[]"));
        panel.add(new JLabel(Messages.format("ticket.status.current", TicketTexts.status(ticket.getStatus()))));
        panel.add(choicesLabel);
        panel.add(choices, "w 320!");
        panel.add(hint, "w 320!");

        int answer = JOptionPane.showConfirmDialog(this, panel,
                Messages.format("ticket.status.title", TicketTexts.reference(ticket.getId())),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (answer != JOptionPane.OK_OPTION || choices.getSelectedItem() == null)
            return Optional.empty();
        return Optional.of((TicketStatus) choices.getSelectedItem());
    }

    /** Shows an error in a dialog. */
    public void showError(String message) {
        JOptionPane.showMessageDialog(this, message, Messages.text("window.title.latestTickets"),
                JOptionPane.ERROR_MESSAGE);
    }

    // ---------------------------------------------------------------- wiring

    private void wireActions() {
        refreshButton.addActionListener(event -> refreshAction.run());
        refreshItem.addActionListener(event -> refreshAction.run());
        refreshItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0));
        moreButton.addActionListener(event -> moreAction.run());
        detailsButton.addActionListener(event -> withSelected(openAction));
        statusButton.addActionListener(event -> withSelected(statusAction));
        reassignButton.addActionListener(event -> withSelected(reassignAction));
    }

    private void withSelected(Consumer<Ticket> action) {
        Ticket ticket = selectedTicket();
        if (ticket != null)
            action.accept(ticket);
    }

    private Ticket selectedTicket() {
        int row = table.getSelectedRow();
        return row >= 0 && row < tableModel.getRowCount() ? tableModel.ticketAt(row) : null;
    }

    private void updateSelectionButtons() {
        boolean selected = selectedTicket() != null;
        detailsButton.setEnabled(selected);
        statusButton.setEnabled(selected);
        reassignButton.setEnabled(selected);
    }

    // ---------------------------------------------------------------- layout

    private void configureTable() {
        table.setRowHeight(ROW_HEIGHT);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setReorderingAllowed(false);
        int[] widths = { 60, 130, 160, 130, 150, 170, 170 };
        for (int column = 0; column < widths.length; column++)
            table.getColumnModel().getColumn(column).setPreferredWidth(widths[column]);
        table.getColumnModel().getColumn(0).setCellRenderer(new ReferenceRenderer());
        table.getColumnModel().getColumn(4).setCellRenderer(new StatusRenderer());
        table.getSelectionModel().addListSelectionListener(event -> {
            if (event.getValueIsAdjusting())
                return;
            updateSelectionButtons();
            withSelected(selectionAction);
        });
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                if (event.getClickCount() == 2 && table.rowAtPoint(event.getPoint()) >= 0)
                    withSelected(openAction);
            }
        });
        // Enter opens the ticket instead of moving to the next row.
        table.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "openTicket");
        table.getActionMap().put("openTicket", new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent event) {
                withSelected(openAction);
            }
        });
    }

    private JMenuBar menuBar() {
        ticketsMenu.add(refreshItem);
        JMenuBar bar = new JMenuBar();
        bar.add(ticketsMenu);
        bar.add(viewMenu);
        return bar;
    }

    private JPanel content() {
        JPanel content = new JPanel(new MigLayout("wrap 1, fill, insets 16 20 16 20", "[grow,fill]",
                "[]12[grow,fill]12[]"));
        content.add(header(), "growx");
        center.add(tableScroll, BorderLayout.CENTER);
        content.add(center, "grow, push");
        content.add(footer(), "growx");
        return content;
    }

    private JPanel header() {
        JPanel header = new JPanel(new MigLayout("insets 0, fillx", "[grow,fill]8[]8[]8[]", "[]2[]"));
        header.add(titleLabel, "cell 0 0");
        header.add(subtitleLabel, "cell 0 1, wmin 0");
        header.add(detailsButton, "cell 1 0 1 2, aligny center, " + BUTTON);
        header.add(statusButton, "cell 2 0 1 2, aligny center, " + BUTTON);
        header.add(reassignButton, "cell 3 0 1 2, aligny center, " + BUTTON);
        return header;
    }

    private JPanel footer() {
        JPanel footer = new JPanel(new MigLayout("insets 0, fillx", "[grow,fill]16[]16[]16[]16[]", "[center]"));
        JPanel hints = new JPanel(new MigLayout("insets 0, wrap 1, gap 0"));
        hints.add(emptyLabel);
        hints.add(sortHint);
        footer.add(hints);
        footer.add(countLabel);
        footer.add(moreButton, BUTTON);
        footer.add(updatedLabel);
        footer.add(refreshButton, BUTTON);
        return footer;
    }

    // --------------------------------------------------------------- refresh

    private void refresh() {
        Ticket selected = selectedTicket();
        List<Ticket> tickets = model.tickets();
        tableModel.setTickets(tickets);
        int keep = -1;
        if (selected != null)
            for (int row = 0; row < tickets.size(); row++)
                if (tickets.get(row).getId() == selected.getId())
                    keep = row;
        if (keep < 0 && !tickets.isEmpty())
            keep = 0;
        if (keep >= 0)
            table.setRowSelectionInterval(keep, keep);
        else
            hideDetail();
        updateSelectionButtons();
        moreButton.setEnabled(model.hasMore());

        countLabel.setText(Messages.format("ticket.list.count", tickets.size()));
        updatedLabel.setText(model.refreshedAt() == null ? " "
                : Messages.format("ticket.list.updated", TicketTexts.dateTime(model.refreshedAt())));
        if (model.error().isPresent()) {
            emptyLabel.setText(model.error().get());
            emptyLabel.setForeground(TicketTexts.ERROR);
        } else {
            emptyLabel.setForeground(TicketTexts.MUTED);
            emptyLabel.setText(tickets.isEmpty() ? Messages.text("ticket.latest.empty") : " ");
        }
    }

    // ----------------------------------------------------------------- table

    /** Table model of the latest tickets. */
    private final class LatestTicketsTableModel extends AbstractTableModel {
        private static final long serialVersionUID = 1L;
        private static final String[] COLUMNS = { "ticket.list.column.reference", "ticket.list.column.opened",
                "ticket.list.column.facility", "ticket.list.column.type", "ticket.list.column.status",
                "ticket.list.column.assignee", "ticket.list.column.author" };

        private List<Ticket> tickets = List.of();

        void setTickets(List<Ticket> tickets) {
            this.tickets = List.copyOf(tickets);
            fireTableDataChanged();
        }

        Ticket ticketAt(int row) {
            return tickets.get(row);
        }

        @Override
        public int getRowCount() {
            return tickets.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMNS.length;
        }

        @Override
        public String getColumnName(int column) {
            return Messages.text(COLUMNS[column]);
        }

        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {
            Ticket ticket = tickets.get(rowIndex);
            return switch (columnIndex) {
                case 0 -> TicketTexts.reference(ticket.getId());
                case 1 -> TicketTexts.dateTime(ticket.getCreatedAt());
                case 2 -> model.facilityName(ticket.getFacilityId());
                case 3 -> TicketTexts.type(ticket.getType());
                case 4 -> TicketTexts.status(ticket.getStatus());
                case 5 -> ticket.getAssigneeId() == null ? Messages.text("ticket.list.notAssigned")
                        : model.employeeName(ticket.getAssigneeId());
                default -> model.employeeName(ticket.getAuthorId());
            };
        }
    }

    /** The status is written in bold, and its color only helps. */
    private final class StatusRenderer extends DefaultTableCellRenderer {
        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                boolean focused, int row, int column) {
            super.getTableCellRendererComponent(table, value, selected, focused, row, column);
            setFont(getFont().deriveFont(Font.BOLD));
            if (!selected)
                setForeground(TicketTexts.statusColor(tableModel.ticketAt(row).getStatus()));
            return this;
        }
    }

    /** The reference goes in bold: it is what the user looks for. */
    private static final class ReferenceRenderer extends DefaultTableCellRenderer {
        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                boolean focused, int row, int column) {
            super.getTableCellRendererComponent(table, value, selected, focused, row, column);
            setFont(getFont().deriveFont(Font.BOLD));
            return this;
        }
    }

    /** Draws an item of a combo with its text in the language in use. */
    private static final class Labeled<T> extends DefaultListCellRenderer {
        private static final long serialVersionUID = 1L;
        private final Function<T, String> text;

        Labeled(Function<T, String> text) {
            this.text = text;
        }

        @Override
        @SuppressWarnings("unchecked")
        public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected,
                boolean focused) {
            super.getListCellRendererComponent(list, value, index, selected, focused);
            setText(text.apply((T) value));
            return this;
        }
    }
}