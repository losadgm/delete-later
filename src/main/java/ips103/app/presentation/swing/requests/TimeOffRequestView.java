package ips103.app.presentation.swing.requests;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.Serial;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;

import javax.swing.AbstractCellEditor;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenuBar;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellEditor;
import javax.swing.table.TableCellRenderer;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.LeaveRequest;
import ips103.app.domain.value.LeaveRequestStatus;
import ips103.app.domain.value.LeaveRequestType;
import ips103.app.presentation.swing.CrashDialog;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.swing.core.ViewMenu;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.employee.EmployeeService;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.exceptions.UnexpectedException;
import ips103.app.service.timeoff.TimeOffRequestService;
import net.miginfocom.swing.MigLayout;

/**
 * View for club members to review and request permissions or PTO.
 */
public final class TimeOffRequestView extends JFrame {
    @Serial
    private static final long serialVersionUID = 1L;
    private static final Color MESSAGE = new Color(0x5F6368);
    private static final Color GRID = new Color(0xDDDDDD);
    private static final Color APPROVED = new Color(0x188038);
    private static final Color PENDING = new Color(0xB06000);
    private static final Color DENIED = new Color(0xB3261E);
    private static final int DEFAULT_WIDTH = 720;
    private static final int DEFAULT_HEIGHT = 520;

    private final TimeOffRequestService service;
    private final Clock clock;
    private final ViewMenu viewMenu;
    private final JLabel titleLabel = new JLabel();
    private final JLabel personalSummaryLabel = new JLabel();
    private final JLabel vacationSummaryLabel = new JLabel();
    private final JLabel sentLabel = new JLabel();
    private final Employee employee;
    private final RequestTableModel tableModel = new RequestTableModel();
    private final JTable table = new JTable(tableModel);
    private final JButton personalButton = new JButton();
    private final JButton vacationButton = new JButton();

    private TimeOffRequestView(ViewChain chain, TimeOffRequestService service, Employee employee, Clock clock) {
        assert chain != null : "the chain cannot be null";
        assert service != null : "service cannot be null";
        assert clock != null : "clock cannot be null";

        this.service = service;
        this.clock = clock;
        this.employee = employee;
        this.viewMenu = new ViewMenu(chain);
        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 22f));
        personalSummaryLabel.setForeground(MESSAGE);
        vacationSummaryLabel.setForeground(MESSAGE);
        personalButton.addActionListener(event -> openCalendarDialog(LeaveRequestType.PERSONAL));
        vacationButton.addActionListener(event -> openCalendarDialog(LeaveRequestType.VACATION));
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowActivated(WindowEvent event) {
                refresh();
            }
        });

        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setJMenuBar(menuBar());
        setContentPane(content());
        configureTable();
        setSize(DEFAULT_WIDTH, DEFAULT_HEIGHT);
        setMinimumSize(new Dimension(640, 400));
        setLocationRelativeTo(null);
        retranslate();
        reloadRequests();
    }

    /**
     * Opens PTO requests for the signed-in employee and attaches the window to the
     * view chain.
     *
     * @param chain     chain of views the window belongs to.
     * @param service   PTO use cases bound to the current session.
     * @param employees employee use cases bound to the current session.
     * @param clock     shared application clock, including the hub's simulated
     *                  time.
     * @return the opened window, or null if the signed-in employee is unavailable.
     */
    public static TimeOffRequestView open(ViewChain chain, TimeOffRequestService service,
            EmployeeService employees, Clock clock) {
        Employee employee = signedInEmployee(employees);
        if (employee == null)
            return null;
        TimeOffRequestView view = new TimeOffRequestView(chain, service, employee, clock);
        chain.attach(view, view::retranslate);
        view.setVisible(true);
        return view;
    }

    /** Applies the texts of the language in use. */
    public void retranslate() {
        setTitle(Messages.text("window.title.requests"));
        viewMenu.retranslate();
        titleLabel.setText(Messages.text("requests.title") + " — " + employee.getName() + " " + employee.getSurname());
        sentLabel.setText(Messages.text("requests.sent"));
        personalButton.setText(Messages.text("requests.add.personal"));
        vacationButton.setText(Messages.text("requests.add.vacation"));
        updateSummary();
        tableModel.fireTableStructureChanged();
        configureTable();
        repaint();
    }

    private JMenuBar menuBar() {
        JMenuBar bar = new JMenuBar();
        bar.add(viewMenu);
        return bar;
    }

    private JPanel content() {
        JPanel content = new JPanel(new MigLayout("wrap 1, fill, insets 20", "[grow,fill]", "[]18[]8[]24[]8[grow,fill]"));
        content.add(titleLabel);
        content.add(personalSummaryLabel);
        content.add(vacationSummaryLabel);
        content.add(requestsHeader(), "growx");
        content.add(tableBox(), "grow");
        return content;
    }

    private JScrollPane tableBox() {
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(GRID));
        return scroll;
    }

    private JPanel requestsHeader() {
        JPanel header = new JPanel(new MigLayout("insets 0", "[][grow,fill][][]", "[]"));
        header.add(sentLabel);
        header.add(new JLabel(" "));
        header.add(personalButton, "h 36!");
        header.add(vacationButton, "h 36!");
        return header;
    }

    private void configureTable() {
        table.setRowHeight(44);
        table.setFillsViewportHeight(true);
        table.setShowHorizontalLines(true);
        table.setShowVerticalLines(true);
        table.setGridColor(GRID);
        if (table.getTableHeader() != null)
            table.getTableHeader().setReorderingAllowed(false);
        table.setTableHeader(null);
        table.setDefaultRenderer(Object.class, new RequestCellRenderer());
        if (table.getColumnCount() == RequestTableModel.COLUMN_COUNT) {
            table.getColumnModel().getColumn(0).setPreferredWidth(320);
            table.getColumnModel().getColumn(1).setPreferredWidth(50);
            table.getColumnModel().getColumn(1).setMaxWidth(70);
            table.getColumnModel().getColumn(2).setPreferredWidth(140);
            table.getColumnModel().getColumn(3).setPreferredWidth(110);
            ButtonCell buttonCell = new ButtonCell();
            table.getColumnModel().getColumn(3).setCellRenderer(buttonCell);
            table.getColumnModel().getColumn(3).setCellEditor(buttonCell);
        }
    }

    private void openCalendarDialog(LeaveRequestType type) {
        RequestCalendarDialog dialog = new RequestCalendarDialog(this,
                (start, end) -> submitRequest(start, end, type), clock, type);
        dialog.setVisible(true);
    }

    private static Employee signedInEmployee(EmployeeService employees) {
        try {
            return employees.currentEmployee();
        } catch (BusinessException error) {
            JOptionPane.showMessageDialog(null, messageOf(error), Messages.text("window.title.requests"),
                    JOptionPane.ERROR_MESSAGE);
        } catch (UnexpectedException fatal) {
            CrashDialog.show(fatal);
        }
        return null;
    }

    private void cancelRequest(LeaveRequest request) {
        try {
            service.cancelRequest(employee.getId(), request.getId(), request.getVersion());
            refresh();
        } catch (BusinessException error) {
            showError(error);
        } catch (UnexpectedException fatal) {
            CrashDialog.show(fatal);
        }
    }

    private void reloadRequests() {
        try {
            tableModel.setRows(service.requestsOf(employee.getId()));
        } catch (BusinessException error) {
            showError(error);
        } catch (UnexpectedException fatal) {
            CrashDialog.show(fatal);
        }
    }

    private void submitRequest(LocalDate startDate, LocalDate endDate, LeaveRequestType type) {
        try {
            service.requestTimeOff(employee.getId(), startDate, endDate, type);
            refresh();
        } catch (BusinessException error) {
            showError(error);
        } catch (UnexpectedException fatal) {
            CrashDialog.show(fatal);
        }
    }

    private void updateSummary() {
        try {
            int year = LocalDate.now(clock).getYear();
            int personal = service.remainingDays(employee.getId(), year, LeaveRequestType.PERSONAL);
            int vacation = service.remainingDays(employee.getId(), year, LeaveRequestType.VACATION);
            personalSummaryLabel.setText(Messages.format("requests.summary.personal", personal));
            vacationSummaryLabel.setText(Messages.format("requests.summary.vacation", vacation));
        } catch (BusinessException error) {
            personalSummaryLabel.setText(messageOf(error));
            vacationSummaryLabel.setText(" ");
        } catch (UnexpectedException fatal) {
            CrashDialog.show(fatal);
        }
    }

    private void refresh() {
        updateSummary();
        reloadRequests();
    }

    private void showError(BusinessException error) {
        showError(messageOf(error));
    }

    private static String messageOf(BusinessException error) {
        return error.validation()
                .map(validation -> validation.errors().stream()
                        .map(rule -> Messages.text("validation." + rule.code()))
                        .collect(Collectors.joining("\n")))
                .orElse(error.getMessage());
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, Messages.text("window.title.requests"),
                JOptionPane.ERROR_MESSAGE);
    }

    private static String period(LeaveRequest request) {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd/MM/uuuu", Messages.locale());
        if (request.getStartDate().equals(request.getEndDate()))
            return formatter.format(request.getStartDate());
        return formatter.format(request.getStartDate()) + " - " + formatter.format(request.getEndDate());
    }

    static final class RequestTableModel extends AbstractTableModel {
        @Serial
        private static final long serialVersionUID = 1L;
        private static final int COLUMN_COUNT = 4;
        private final List<LeaveRequest> rows = new ArrayList<>();

        void setRows(List<LeaveRequest> rows) {
            this.rows.clear();
            this.rows.addAll(rows);
            fireTableDataChanged();
        }

        @Override
        public int getRowCount() {
            return rows.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMN_COUNT;
        }

        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {
            LeaveRequest row = rows.get(rowIndex);
            return switch (columnIndex) {
                case 0 -> period(row);
                case 1 -> Messages.text(row.getType() == LeaveRequestType.PERSONAL
                        ? "requests.type.personal.short" : "requests.type.vacation.short");
                case 2 -> Messages.text(switch (row.getStatus()) {
                    case APPROVED -> "requests.status.approved";
                    case PENDING -> "requests.status.pending";
                    case DENIED -> "requests.status.denied";
                });
                case 3 -> row.getStatus() == LeaveRequestStatus.PENDING ? Messages.text("button.cancel") : "";
                default -> "";
            };
        }

        @Override
        public boolean isCellEditable(int rowIndex, int columnIndex) {
            return columnIndex == 3 && statusAt(rowIndex) == LeaveRequestStatus.PENDING;
        }

        private LeaveRequestStatus statusAt(int rowIndex) {
            return rows.get(rowIndex).getStatus();
        }
    }

    private static final class RequestCellRenderer extends DefaultTableCellRenderer {
        @Serial
        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected, boolean focused,
                int row, int column) {
            Component component = super.getTableCellRendererComponent(table, value, selected, focused, row, column);
            setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
            setHorizontalAlignment(column == 1 || column == 2 ? SwingConstants.CENTER : SwingConstants.LEFT);
            setFont(getFont().deriveFont(column == 2 ? Font.BOLD : Font.PLAIN));
            if (!selected && column == 2) {
                RequestTableModel model = (RequestTableModel) table.getModel();
                setForeground(switch (model.statusAt(table.convertRowIndexToModel(row))) {
                    case APPROVED -> APPROVED;
                    case PENDING -> PENDING;
                    case DENIED -> DENIED;
                });
            } else if (!selected) {
                setForeground(table.getForeground());
            }
            return component;
        }
    }

    private final class ButtonCell extends AbstractCellEditor implements TableCellRenderer, TableCellEditor {
        @Serial
        private static final long serialVersionUID = 1L;
        private final JButton button = new JButton();
        private final JLabel empty = new JLabel();
        private LeaveRequest request;

        private ButtonCell() {
            button.setFocusPainted(false);
            button.addActionListener(event -> {
                LeaveRequest selectedRequest = request;
                fireEditingStopped();
                if (selectedRequest != null)
                    cancelRequest(selectedRequest);
            });
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected, boolean focused,
                int row, int column) {
            return component(value);
        }

        @Override
        public Component getTableCellEditorComponent(JTable table, Object value, boolean selected, int row,
                int column) {
            request = tableModel.rows.get(table.convertRowIndexToModel(row));
            return component(value);
        }

        @Override
        public Object getCellEditorValue() {
            return button.getText();
        }

        private Component component(Object value) {
            String text = value == null ? "" : value.toString();
            if (text.isBlank())
                return empty;
            button.setText(text);
            return button;
        }
    }

    static final class RequestCalendarDialog extends JDialog {
        @Serial
        private static final long serialVersionUID = 1L;
        private static final Color SELECTED = new Color(0xDDEBFF);
        private static final Color TODAY_BORDER = new Color(0x1A73E8);
        private static final Dimension DAY_SIZE = new Dimension(44, 36);

        private final JLabel monthLabel = new JLabel("", SwingConstants.CENTER);
        private final JLabel selectionLabel = new JLabel(" ");
        private final JPanel daysPanel = new JPanel(new GridLayout(0, 7, 4, 4));
        private final BiConsumer<LocalDate, LocalDate> acceptAction;
        private final Clock clock;
        private YearMonth month;
        private LocalDate rangeStart;
        private LocalDate rangeEnd;

        RequestCalendarDialog(JFrame owner, BiConsumer<LocalDate, LocalDate> acceptAction, Clock clock,
                LeaveRequestType type) {
            super(owner, Messages.text(type == LeaveRequestType.PERSONAL
                    ? "requests.calendar.personal.title" : "requests.calendar.vacation.title"), true);
            this.acceptAction = acceptAction;
            this.clock = clock;
            this.month = YearMonth.now(clock);
            selectionLabel.setForeground(MESSAGE);
            setContentPane(content());
            rebuildCalendar();
            pack();
            setLocationRelativeTo(owner);
        }

        private JPanel content() {
            JButton previous = new JButton("<");
            JButton next = new JButton(">");
            previous.addActionListener(event -> {
                month = month.minusMonths(1);
                rebuildCalendar();
            });
            next.addActionListener(event -> {
                month = month.plusMonths(1);
                rebuildCalendar();
            });

            JButton accept = new JButton(Messages.text("button.accept"));
            JButton cancel = new JButton(Messages.text("button.cancel"));
            accept.addActionListener(event -> accept());
            cancel.addActionListener(event -> dispose());

            JPanel panel = new JPanel(new MigLayout("wrap 1, fillx, insets 14", "[grow,fill]", "[]8[]12[]12[]"));
            JPanel header = new JPanel(new MigLayout("insets 0", "[][grow,fill][]", "[]"));
            header.add(previous, "w 42!");
            header.add(monthLabel);
            header.add(next, "w 42!");

            panel.add(header);
            panel.add(daysPanel);
            panel.add(selectionLabel);
            JPanel actions = new JPanel(new MigLayout("insets 0", "[grow,fill][][]", "[]"));
            actions.add(new JLabel());
            actions.add(cancel);
            actions.add(accept);
            panel.add(actions);
            return panel;
        }

        private void rebuildCalendar() {
            daysPanel.removeAll();
            monthLabel.setText(month.getMonth().getDisplayName(java.time.format.TextStyle.FULL, Locale.getDefault())
                    + " " + month.getYear());
            for (DayOfWeek day : DayOfWeek.values()) {
                JLabel label = new JLabel(day.getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault()),
                        SwingConstants.CENTER);
                label.setFont(label.getFont().deriveFont(Font.BOLD));
                daysPanel.add(label);
            }

            int firstDay = month.atDay(1).getDayOfWeek().getValue();
            for (int blank = 1; blank < firstDay; blank++)
                daysPanel.add(new JLabel());

            for (int day = 1; day <= month.lengthOfMonth(); day++)
                daysPanel.add(dayButton(month.atDay(day)));

            daysPanel.revalidate();
            daysPanel.repaint();
            updateSelectionLabel();
        }

        private JButton dayButton(LocalDate date) {
            JButton button = new JButton(String.valueOf(date.getDayOfMonth()));
            button.setPreferredSize(DAY_SIZE);
            button.setFocusPainted(false);
            button.setBorder(BorderFactory.createLineBorder(date.equals(LocalDate.now(clock)) ? TODAY_BORDER : GRID));
            if (isSelected(date))
                button.setBackground(SELECTED);
            button.addActionListener(event -> select(date));
            return button;
        }

        private void select(LocalDate date) {
            if (rangeStart == null || rangeEnd != null) {
                rangeStart = date;
                rangeEnd = null;
            } else if (date.isBefore(rangeStart)) {
                rangeEnd = rangeStart;
                rangeStart = date;
            } else {
                rangeEnd = date;
            }
            rebuildCalendar();
        }

        private boolean isSelected(LocalDate date) {
            if (rangeStart == null)
                return false;
            if (rangeEnd == null)
                return date.equals(rangeStart);
            return !date.isBefore(rangeStart) && !date.isAfter(rangeEnd);
        }

        private void updateSelectionLabel() {
            DateTimeFormatter formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM);
            if (rangeStart == null) {
                selectionLabel.setText(Messages.text("requests.calendar.empty"));
            } else if (rangeEnd == null || rangeStart.equals(rangeEnd)) {
                selectionLabel.setText(Messages.format("requests.calendar.selected", formatter.format(rangeStart)));
            } else {
                selectionLabel.setText(Messages.format("requests.calendar.selectedRange", formatter.format(rangeStart),
                        formatter.format(rangeEnd)));
            }
        }

        private void accept() {
            if (rangeStart == null)
                return;
            LocalDate end = rangeEnd == null ? rangeStart : rangeEnd;
            acceptAction.accept(rangeStart, end);
            dispose();
        }
    }
}
