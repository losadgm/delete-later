package ips103.app.presentation.swing.ticket.list;

import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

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
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

import ips103.app.domain.entity.Ticket;
import ips103.app.domain.value.TicketStatus;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.swing.core.ViewMenu;
import ips103.app.presentation.swing.ticket.Notice;
import ips103.app.presentation.swing.ticket.TicketTexts;
import ips103.app.presentation.swing.ticket.list.TicketsViewModel.Tab;
import ips103.app.presentation.utils.i18n.Messages;
import net.miginfocom.swing.MigLayout;

/**
 * The one window of the tickets of an employee: a tab with the tickets they
 * opened and a tab with the tickets assigned to them, filters shared by both
 * tabs, and the buttons to open a new ticket or the detail of one.
 */
public class TicketsView extends JFrame {
    private static final long serialVersionUID = 1L;
    private static final int ROW_HEIGHT = 32;
    private static final int DEFAULT_WIDTH = 1120;
    private static final int DEFAULT_HEIGHT = 720;

    private final TicketsViewModel model;
    private final ViewMenu viewMenu;
    private final JMenu ticketsMenu = new JMenu();
    private final JMenuItem newTicketItem = new JMenuItem();
    private final JMenuItem refreshItem = new JMenuItem();

    private final JLabel titleLabel = new JLabel();
    private final JLabel subtitleLabel = new JLabel();
    private final JButton newTicketButton = new JButton();

    private final JLabel statusFilterLabel = new JLabel();
    private final JComboBox<TicketStatus> statusFilter = new JComboBox<>();
    private final JLabel facilityFilterLabel = new JLabel();
    private final JComboBox<Long> facilityFilter = new JComboBox<>();
    private final JLabel searchLabel = new JLabel();
    private final JTextField searchField = new JTextField(22);
    private final JLabel countLabel = new JLabel(" ");

    private final JTabbedPane tabs = new JTabbedPane();
    private final Notice replyNotice = new Notice(Notice.Kind.WARNING);
    private final TicketTable createdTable = new TicketTable(Tab.CREATED);
    private final TicketTable assignedTable = new TicketTable(Tab.ASSIGNED);
    private final JLabel emptyLabel = new JLabel(" ");

    private final JLabel sortHint = new JLabel();
    private final JButton refreshButton = new JButton();
    private final JButton viewDetailsButton = new JButton();

    private final JLabel signedInLabel = new JLabel(" ");
    private final JLabel updatedLabel = new JLabel(" ");

    private Runnable newTicketAction = () -> {
    };
    private Runnable refreshAction = () -> {
    };
    private Consumer<Ticket> openAction = ticket -> {
    };
    /** True while the window fills its own filters, so it does not react to itself. */
    private boolean updating;
    private Map<Long, String> facilitiesShown = Map.of();

    /**
     * Creates the window.
     *
     * @param chain chain of views the window belongs to.
     * @param model state of the window.
     */
    public TicketsView(ViewChain chain, TicketsViewModel model) {
        assert chain != null : "the chain cannot be null";
        assert model != null : "model cannot be null";

        this.model = model;
        this.viewMenu = new ViewMenu(chain);
        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 20f));
        subtitleLabel.setForeground(TicketTexts.MUTED);
        countLabel.setForeground(TicketTexts.MUTED);
        sortHint.setForeground(TicketTexts.MUTED);
        emptyLabel.setForeground(TicketTexts.MUTED);
        updatedLabel.setForeground(TicketTexts.MUTED);
        newTicketButton.putClientProperty("JButton.buttonType", "default");

        wireFilters();
        wireActions();

        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setJMenuBar(menuBar());
        setContentPane(content());
        setSize(DEFAULT_WIDTH, DEFAULT_HEIGHT);
        setLocationRelativeTo(null);
        getRootPane().setDefaultButton(viewDetailsButton);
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
        setTitle(Messages.text("window.title.tickets"));
        viewMenu.retranslate();
        TicketTexts.label(ticketsMenu, Messages.text("ticket.list.menu"));
        TicketTexts.label(newTicketItem, Messages.text("ticket.list.new"));
        TicketTexts.label(refreshItem, Messages.text("ticket.list.refresh"));
        titleLabel.setText(Messages.text("window.title.tickets"));
        subtitleLabel.setText(Messages.text("ticket.list.subtitle"));
        TicketTexts.label(newTicketButton, Messages.text("ticket.list.new"));
        TicketTexts.label(statusFilterLabel, Messages.text("ticket.list.filter.status"), statusFilter);
        TicketTexts.label(facilityFilterLabel, Messages.text("ticket.list.filter.facility"), facilityFilter);
        TicketTexts.label(searchLabel, Messages.text("ticket.list.filter.search"), searchField);
        searchField.putClientProperty("JTextField.placeholderText", Messages.text("ticket.list.filter.searchHint"));
        sortHint.setText(Messages.text("ticket.list.sorted"));
        TicketTexts.label(refreshButton, Messages.text("ticket.list.refresh"));
        TicketTexts.label(viewDetailsButton, Messages.text("ticket.list.viewDetails"));
        createdTable.retranslate();
        assignedTable.retranslate();
        statusFilter.repaint();
        facilityFilter.repaint();
        refresh();
        revalidate();
        repaint();
    }

    /** @param action action that opens the window of a new ticket. */
    public void setNewTicketAction(Runnable action) {
        assert action != null : "the action cannot be null";
        this.newTicketAction = action;
    }

    /** @param action action that loads the tickets again. */
    public void setRefreshAction(Runnable action) {
        assert action != null : "the action cannot be null";
        this.refreshAction = action;
    }

    /** @param action action that opens the detail of a ticket. */
    public void setOpenAction(Consumer<Ticket> action) {
        assert action != null : "the action cannot be null";
        this.openAction = action;
    }

    /** Shows an error in a dialog. */
    public void showError(String message) {
        JOptionPane.showMessageDialog(this, message, Messages.text("window.title.tickets"),
                JOptionPane.ERROR_MESSAGE);
    }

    // ---------------------------------------------------------------- wiring

    private void wireFilters() {
        statusFilter.addItem(null);
        for (TicketStatus status : TicketStatus.values())
            statusFilter.addItem(status);
        statusFilter.setRenderer(new Labeled<TicketStatus>(status -> status == null
                ? Messages.text("ticket.list.filter.allStatuses")
                : TicketTexts.status(status)));
        facilityFilter.setRenderer(new Labeled<Long>(id -> id == null || id == 0
                ? Messages.text("ticket.list.filter.allFacilities")
                : model.facilityName(id)));
        statusFilter.addActionListener(event -> filtersChanged());
        facilityFilter.addActionListener(event -> filtersChanged());
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                filtersChanged();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                filtersChanged();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                filtersChanged();
            }
        });
        tabs.addChangeListener(event -> {
            if (!updating)
                model.setTab(tabs.getSelectedIndex() == 1 ? Tab.ASSIGNED : Tab.CREATED);
        });
    }

    private void wireActions() {
        newTicketButton.addActionListener(event -> newTicketAction.run());
        newTicketItem.addActionListener(event -> newTicketAction.run());
        newTicketItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_N, InputEvent.CTRL_DOWN_MASK));
        refreshButton.addActionListener(event -> refreshAction.run());
        refreshItem.addActionListener(event -> refreshAction.run());
        refreshItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0));
        viewDetailsButton.addActionListener(event -> openSelected());
    }

    private void filtersChanged() {
        if (updating)
            return;
        Long facility = (Long) facilityFilter.getSelectedItem();
        model.setFilters((TicketStatus) statusFilter.getSelectedItem(), facility == null ? 0 : facility,
                searchField.getText());
    }

    private void openSelected() {
        Ticket ticket = currentTable().selectedTicket();
        if (ticket != null)
            openAction.accept(ticket);
    }

    private TicketTable currentTable() {
        return model.tab() == Tab.ASSIGNED ? assignedTable : createdTable;
    }

    // ---------------------------------------------------------------- layout

    private JMenuBar menuBar() {
        ticketsMenu.add(newTicketItem);
        ticketsMenu.add(refreshItem);
        JMenuBar bar = new JMenuBar();
        bar.add(ticketsMenu);
        bar.add(viewMenu);
        return bar;
    }

    private JPanel content() {
        JPanel content = new JPanel(new MigLayout("wrap 1, fill, insets 16 20 0 20", "[grow,fill]",
                "[]12[]8[grow,fill]8[]8[]"));
        content.add(header(), "growx");
        content.add(filters(), "growx");
        tabs.addTab("", tabContent(true));
        tabs.addTab("", tabContent(false));
        content.add(tabs, "grow, push");
        content.add(footer(), "growx");
        content.add(statusBar(), "growx, gapleft -20, gapright -20");
        return content;
    }

    private JPanel header() {
        JPanel header = new JPanel(new MigLayout("insets 0, fillx", "[grow,fill][]", "[]2[]"));
        header.add(titleLabel, "cell 0 0");
        header.add(subtitleLabel, "cell 0 1, wmin 0");
        header.add(newTicketButton, "cell 1 0 1 2, aligny center, h 34!");
        return header;
    }

    private JPanel filters() {
        JPanel filters = new JPanel(new MigLayout("insets 0", "[]6[]20[]6[]20[]6[]push[]"));
        filters.add(statusFilterLabel);
        filters.add(statusFilter, "growx");
        filters.add(facilityFilterLabel);
        filters.add(facilityFilter, "growx");
        filters.add(searchLabel);
        filters.add(searchField);
        filters.add(countLabel);
        return filters;
    }

    private JPanel tabContent(boolean withNotice) {
        JPanel panel = new JPanel(new MigLayout("wrap 1, fill, insets 12", "[grow,fill]", withNotice
                ? "[]8[grow,fill]"
                : "[grow,fill]"));
        if (withNotice)
            panel.add(replyNotice, "growx, hidemode 3");
        panel.add(new JScrollPane(withNotice ? createdTable.table : assignedTable.table), "grow, push");
        return panel;
    }

    private JPanel footer() {
        JPanel footer = new JPanel(new MigLayout("insets 0, fillx", "[grow,fill]8[]8[]"));
        JPanel hints = new JPanel(new MigLayout("insets 0, wrap 1, gap 0"));
        hints.add(emptyLabel);
        hints.add(sortHint);
        footer.add(hints);
        footer.add(refreshButton);
        footer.add(viewDetailsButton);
        return footer;
    }

    private JPanel statusBar() {
        JPanel bar = new JPanel(new MigLayout("insets 4 12 4 12, fillx", "[grow,fill][]"));
        bar.setBackground(new Color(0xEDECE7));
        bar.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(0xD4D2CA)));
        bar.add(signedInLabel);
        bar.add(updatedLabel);
        return bar;
    }

    // --------------------------------------------------------------- refresh

    private void refresh() {
        updating = true;
        try {
            refreshFacilityFilter();
            tabs.setSelectedIndex(model.tab() == Tab.ASSIGNED ? 1 : 0);
            tabs.setTitleAt(0, createdTabTitle());
            tabs.setTitleAt(1, Messages.format("ticket.list.tab.assigned", model.all(Tab.ASSIGNED).size()));
            createdTable.setTickets(model.visible(Tab.CREATED));
            assignedTable.setTickets(model.visible(Tab.ASSIGNED));
        } finally {
            updating = false;
        }
        int shown = model.visible(model.tab()).size();
        int total = model.all(model.tab()).size();
        countLabel.setText(shown == total ? Messages.format("ticket.list.count", total)
                : Messages.format("ticket.list.countFiltered", shown, total));
        refreshReplyNotice();
        refreshMessages(total, shown);
        refreshStatusBar();
        viewDetailsButton.setEnabled(currentTable().selectedTicket() != null);
    }

    private String createdTabTitle() {
        String title = Messages.format("ticket.list.tab.created", model.all(Tab.CREATED).size());
        int waiting = model.waitingForMyReply().size();
        if (waiting == 0)
            return title;
        return "<html>" + title + " &nbsp;<b><font color='#7A4300'>"
                + Messages.format("ticket.list.tab.needsReply", waiting) + "</font></b></html>";
    }

    private void refreshFacilityFilter() {
        if (Objects.equals(facilitiesShown, model.facilityNames()))
            return;
        Long selected = (Long) facilityFilter.getSelectedItem();
        facilityFilter.removeAllItems();
        facilityFilter.addItem(0L);
        List<Long> ids = new ArrayList<>(model.facilityNames().keySet());
        ids.sort((a, b) -> model.facilityName(a).compareToIgnoreCase(model.facilityName(b)));
        ids.forEach(facilityFilter::addItem);
        facilityFilter.setSelectedItem(selected != null && model.facilityNames().containsKey(selected) ? selected : 0L);
        facilitiesShown = model.facilityNames();
    }

    private void refreshReplyNotice() {
        List<Ticket> waiting = model.waitingForMyReply();
        if (waiting.isEmpty()) {
            replyNotice.hideNotice();
        } else if (waiting.size() == 1) {
            Ticket ticket = waiting.get(0);
            String assignee = ticket.getAssigneeId() == null ? "" : model.employeeName(ticket.getAssigneeId());
            replyNotice.show(Messages.format("ticket.list.waiting.one", TicketTexts.reference(ticket.getId())),
                    Messages.format("ticket.list.waiting.oneHint", assignee));
        } else {
            replyNotice.show(Messages.format("ticket.list.waiting.many", waiting.size()),
                    Messages.text("ticket.list.waiting.manyHint"));
        }
    }

    private void refreshMessages(int total, int shown) {
        if (model.error().isPresent()) {
            emptyLabel.setText(model.error().get());
            emptyLabel.setForeground(TicketTexts.ERROR);
            return;
        }
        emptyLabel.setForeground(TicketTexts.MUTED);
        if (total == 0)
            emptyLabel.setText(Messages.text(model.tab() == Tab.CREATED ? "ticket.list.empty.created"
                    : "ticket.list.empty.assigned"));
        else if (shown == 0)
            emptyLabel.setText(Messages.text("ticket.list.empty.filtered"));
        else
            emptyLabel.setText(" ");
    }

    private void refreshStatusBar() {
        String name = model.userName();
        signedInLabel.setText(name.isEmpty() ? Messages.text("ticket.new.noSession")
                : "<html>" + Messages.format("ticket.list.signedIn", "<b>" + name + "</b>") + "</html>");
        updatedLabel.setText(model.refreshedAt() == null ? " "
                : Messages.format("ticket.list.updated", TicketTexts.dateTime(model.refreshedAt())));
    }

    // ----------------------------------------------------------------- table

    /** A table of tickets, with the column that changes with its tab. */
    private final class TicketTable {
        private final Tab tab;
        private final TicketTableModel tableModel;
        private final JTable table;

        TicketTable(Tab tab) {
            this.tab = tab;
            this.tableModel = new TicketTableModel(tab);
            this.table = new JTable(tableModel);
            table.setRowHeight(ROW_HEIGHT);
            table.setFillsViewportHeight(true);
            table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            table.getTableHeader().setReorderingAllowed(false);
            table.setAutoCreateRowSorter(false);
            int[] widths = { 60, 130, 140, 130, 300, 150, 130 };
            for (int column = 0; column < widths.length; column++)
                table.getColumnModel().getColumn(column).setPreferredWidth(widths[column]);
            table.getColumnModel().getColumn(0).setCellRenderer(new ReferenceRenderer());
            table.getColumnModel().getColumn(4).setCellRenderer(new StatusRenderer());
            table.getSelectionModel().addListSelectionListener(event -> {
                if (!event.getValueIsAdjusting() && !updating)
                    viewDetailsButton.setEnabled(selectedTicket() != null);
            });
            table.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent event) {
                    if (event.getClickCount() == 2 && table.rowAtPoint(event.getPoint()) >= 0)
                        openSelected();
                }
            });
            // Enter opens the ticket instead of moving to the next row.
            table.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                    .put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "openTicket");
            table.getActionMap().put("openTicket", new AbstractAction() {
                private static final long serialVersionUID = 1L;

                @Override
                public void actionPerformed(ActionEvent event) {
                    openSelected();
                }
            });
        }

        void setTickets(List<Ticket> tickets) {
            Ticket selected = selectedTicket();
            tableModel.setTickets(tickets);
            int keep = -1;
            if (selected != null)
                for (int row = 0; row < tickets.size(); row++)
                    if (tickets.get(row).getId() == selected.getId())
                        keep = row;
            // The first row starts selected, so Enter or View details work at once.
            if (keep < 0 && !tickets.isEmpty())
                keep = 0;
            if (keep >= 0)
                table.setRowSelectionInterval(keep, keep);
        }

        Ticket selectedTicket() {
            int row = table.getSelectedRow();
            return row >= 0 && row < tableModel.getRowCount() ? tableModel.ticketAt(row) : null;
        }

        void retranslate() {
            for (int column = 0; column < table.getColumnModel().getColumnCount(); column++)
                table.getColumnModel().getColumn(column).setHeaderValue(tableModel.getColumnName(column));
            table.getTableHeader().repaint();
            table.repaint();
        }

        /** The status is written with a hint of who has to act, and its color only helps. */
        private final class StatusRenderer extends DefaultTableCellRenderer {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                    boolean focused, int row, int column) {
                super.getTableCellRendererComponent(table, value, selected, focused, row, column);
                Ticket ticket = tableModel.ticketAt(row);
                String text = TicketTexts.status(ticket.getStatus());
                if (ticket.getStatus() == TicketStatus.PENDING_RESPONSE)
                    text += "  ·  " + Messages.text(tab == Tab.CREATED ? "ticket.list.status.yourReply"
                            : "ticket.list.status.waitingAuthor");
                setText(text);
                setFont(getFont().deriveFont(Font.BOLD));
                if (!selected)
                    setForeground(TicketTexts.statusColor(ticket.getStatus()));
                return this;
            }
        }

        /** The reference goes in bold: it is what the user looks for. */
        private final class ReferenceRenderer extends DefaultTableCellRenderer {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                    boolean focused, int row, int column) {
                super.getTableCellRendererComponent(table, value, selected, focused, row, column);
                setFont(getFont().deriveFont(Font.BOLD));
                return this;
            }
        }
    }

    /** Table model of a list of tickets. */
    private final class TicketTableModel extends AbstractTableModel {
        private static final long serialVersionUID = 1L;
        private static final String[] COLUMNS = { "ticket.list.column.reference", "ticket.list.column.opened",
                "ticket.list.column.facility", "ticket.list.column.type", "ticket.list.column.status", "",
                "ticket.list.column.updated" };

        private final Tab tab;
        private List<Ticket> tickets = List.of();

        TicketTableModel(Tab tab) {
            this.tab = tab;
        }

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
            if (column == 5)
                return Messages.text(tab == Tab.CREATED ? "ticket.list.column.assignee" : "ticket.list.column.author");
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
                case 5 -> tab == Tab.CREATED ? assigneeName(ticket) : model.employeeName(ticket.getAuthorId());
                default -> TicketTexts.dateTime(ticket.getUpdatedAt());
            };
        }

        private String assigneeName(Ticket ticket) {
            return ticket.getAssigneeId() == null ? Messages.text("ticket.list.notAssigned")
                    : model.employeeName(ticket.getAssigneeId());
        }
    }

    /**
     * Draws an item of a combo with its text in the language in use.
     */
    private static final class Labeled<T> extends DefaultListCellRenderer {
        private static final long serialVersionUID = 1L;
        private final java.util.function.Function<T, String> text;

        Labeled(java.util.function.Function<T, String> text) {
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

    /**
     * Filters the list by one facility, as another window proposes it.
     *
     * @param facilityId the facility.
     */
    public void selectFacilityFilter(long facilityId) {
        refreshFacilityFilter();
        facilityFilter.setSelectedItem(facilityId);
        filtersChanged();
    }

}
