package ips103.app.presentation.swing.employee.list;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenuBar;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.value.EmployeeCriteria;
import ips103.app.domain.value.WorkdayType;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.swing.core.ViewMenu;
import ips103.app.presentation.utils.i18n.Messages;
import net.miginfocom.swing.MigLayout;

/**
 * Window that lists the employees with their search, filters, sort and
 * pagination.
 */
public class EmployeeListView extends JFrame {
    private static final long serialVersionUID = 1L;

    private static final Color ERROR = new Color(0xD93025);
    private static final Color MESSAGE = new Color(0x5F6368);
    private static final Color GRID = new Color(0xDDDDDD);

    private static final String[] WORKDAY_KEYS = { "list.filter.workdayType.any", "workday.fullTime",
            "workday.partTime" };
    private static final String ARROW_UP = "▲";
    private static final String ARROW_DOWN = "▼";
    /** Text of a gap between the page numbers that are not shown. */
    private static final String ELLIPSIS = "…";

    private static final int ACTIONS_COLUMN = 4;
    /** Row of an action point that is not over any row of the table. */
    private static final int NO_ROW = -1;
    /** There is no button of the actions column under the pointer. */
    private static final ActionPoint NO_ACTION = new ActionPoint(NO_ROW, Action.NONE);
    private static final int ROW_HEIGHT = 40;
    private static final int BUTTON_HEIGHT = 28;
    /**
     * Room the window needs to come back to when it is restored or un-maximized.
     */
    private static final int DEFAULT_WIDTH = 1200;
    private static final int DEFAULT_HEIGHT = 800;
    private static final int PAD = 6;
    private static final int GAP = 6;
    private static final int CELL_PADDING = 4;
    /**
     * Pages shown around the current one (the first and the last are always shown).
     */
    private static final int PAGE_WINDOW = 1;

    private final EmployeeListViewModel model;
    private final EmployeeTableModel tableModel = new EmployeeTableModel();
    private final ActionsRenderer actionsRenderer = new ActionsRenderer();
    private final JTable table = new JTable(tableModel);
    private final JTextField searchField = new JTextField();
    private final JComboBox<String> workdayCombo = new JComboBox<>();
    private final JLabel workdayLabel = new JLabel();
    private final JLabel titleLabel = new JLabel();
    private final JLabel subtitleLabel = new JLabel();
    private final ViewMenu viewMenu;
    private final JLabel resultsLabel = new JLabel(" ");
    private final JLabel pageLabel = new JLabel();
    private final JPanel pageNumbers = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
    private final JButton previousButton = new JButton();
    private final JButton nextButton = new JButton();
    private final JButton addButton = new JButton();

    private boolean rebuilding;
    /** Button of the actions column under the pointer, so it can be highlighted. */
    private ActionPoint hoveredAction = NO_ACTION;
    /** Button of the actions column that is being pressed. */
    private ActionPoint pressedAction = NO_ACTION;
    private Consumer<String> searchAction = text -> {
    };
    private Consumer<Optional<WorkdayType>> workdayTypeAction = type -> {
    };
    private BiConsumer<EmployeeCriteria.SortableColumns, Boolean> sortAction = (column, ascending) -> {
    };
    private IntConsumer pageAction = page -> {
    };
    private Runnable addAction = () -> {
    };
    private Consumer<Employee> editAction = employee -> {
    };
    private Consumer<Employee> deleteAction = employee -> {
    };

    /**
     * Creates the window of the employee list.
     *
     * @param chain chain of views the window belongs to.
     * @param model state of the window.
     */
    public EmployeeListView(ViewChain chain, EmployeeListViewModel model) {
        assert chain != null : "the chain cannot be null";
        assert model != null : "model cannot be null";
        this.model = model;
        this.viewMenu = new ViewMenu(chain);

        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 20f));
        subtitleLabel.setForeground(MESSAGE);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setJMenuBar(menuBar());
        setContentPane(content());
        table.setRowHeight(ROW_HEIGHT);
        table.setFillsViewportHeight(true);
        table.setShowHorizontalLines(true);
        table.setShowVerticalLines(true);
        table.setGridColor(GRID);
        table.setDefaultRenderer(Object.class, new CellRenderer());
        table.getTableHeader().setReorderingAllowed(false);
        table.getColumnModel().getColumn(0).setPreferredWidth(110);
        table.getColumnModel().getColumn(1).setPreferredWidth(140);
        table.getColumnModel().getColumn(2).setPreferredWidth(140);
        table.getColumnModel().getColumn(3).setPreferredWidth(220);
        table.getColumnModel().getColumn(ACTIONS_COLUMN).setPreferredWidth(200);
        table.getColumnModel().getColumn(ACTIONS_COLUMN).setCellRenderer(actionsRenderer);
        table.getTableHeader().setDefaultRenderer(new SortHeaderRenderer());
        wireComboActions();
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent event) {
                setPressed(actionAt(event));
            }

            @Override
            public void mouseReleased(MouseEvent event) {
                setPressed(NO_ACTION);
            }

            @Override
            public void mouseClicked(MouseEvent event) {
                clickOnActions(event);
            }

            @Override
            public void mouseExited(MouseEvent event) {
                setHovered(NO_ACTION);
                setPressed(NO_ACTION);
            }
        });
        table.addMouseMotionListener(new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent event) {
                setHovered(actionAt(event));
            }

            @Override
            public void mouseDragged(MouseEvent event) {
                setHovered(actionAt(event));
            }
        });
        table.getTableHeader().addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                clickOnHeader(event);
            }
        });
        setSize(DEFAULT_WIDTH, DEFAULT_HEIGHT);
        setLocationRelativeTo(null);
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
        setTitle(Messages.text("window.title.list"));
        viewMenu.retranslate();
        titleLabel.setText(Messages.text("window.title.list"));
        subtitleLabel.setText(Messages.text("list.subtitle"));
        searchField.putClientProperty("JTextField.placeholderText", Messages.text("list.search"));
        previousButton.setText(Messages.text("list.previous"));
        nextButton.setText(Messages.text("list.next"));
        addButton.setText(Messages.text("list.add"));
        workdayLabel.setText(Messages.text("list.filter.workdayType"));

        int workday = Math.max(0, workdayCombo.getSelectedIndex());
        rebuild(workdayCombo, WORKDAY_KEYS, workday);

        for (int column = 0; column < table.getColumnModel().getColumnCount(); column++)
            table.getColumnModel().getColumn(column).setHeaderValue(tableModel.getColumnName(column));
        table.getTableHeader().repaint();
        refresh();
        revalidate();
        repaint();
    }

    /** Shows an error in a dialog. */
    public void showError(String message) {
        JOptionPane.showMessageDialog(this, message, Messages.text("window.title.list"),
                JOptionPane.ERROR_MESSAGE);
    }

    /** Sets the action of the search field. */
    public void setSearchAction(Consumer<String> searchAction) {
        this.searchAction = searchAction;
    }

    /** Sets the action of the workday type filter. */
    public void setWorkdayTypeAction(Consumer<Optional<WorkdayType>> workdayTypeAction) {
        this.workdayTypeAction = workdayTypeAction;
    }

    /** Sets the action of the sort column and direction. */
    public void setSortAction(BiConsumer<EmployeeCriteria.SortableColumns, Boolean> sortAction) {
        this.sortAction = sortAction;
    }

    /** Sets the action that jumps to a page number (0-based). */
    public void setPageAction(IntConsumer pageAction) {
        this.pageAction = pageAction;
    }

    /** Sets the action that opens the create employee window. */
    public void setAddAction(Runnable addAction) {
        this.addAction = addAction;
    }

    /** Sets the action that opens the edit window of an employee. */
    public void setEditAction(Consumer<Employee> editAction) {
        this.editAction = editAction;
    }

    /** Sets the action that deletes an employee. */
    public void setDeleteAction(Consumer<Employee> deleteAction) {
        this.deleteAction = deleteAction;
    }

    private JMenuBar menuBar() {
        JMenuBar bar = new JMenuBar();
        bar.add(viewMenu);
        return bar;
    }

    private JPanel content() {
        JPanel content = new JPanel(
                new MigLayout("wrap 1, fillx, insets 12", "[grow,fill]", "[]2[]10[]0[grow,fill]10[]10[]"));
        content.add(titleLabel, "growx");
        content.add(subtitleLabel, "growx");
        content.add(toolbar(), "growx");
        content.add(tableBox(), "grow, push");
        content.add(footer(), "growx");
        content.add(addBar(), "growx");
        return content;
    }

    /**
     * The table inside a white box, so its top margin is white and not the view
     * colour.
     */
    private JPanel tableBox() {
        JPanel box = new JPanel(new BorderLayout());
        box.setBackground(Color.WHITE);
        box.setBorder(BorderFactory.createEmptyBorder(CELL_PADDING, 0, 0, 0));
        box.add(new JScrollPane(table), BorderLayout.CENTER);
        return box;
    }

    private JPanel toolbar() {
        JPanel toolbar = new JPanel(
                new MigLayout("fillx, insets 0", "[grow,fill]16[160]", "[]2[]"));
        workdayLabel.setFont(workdayLabel.getFont().deriveFont(Font.PLAIN, 11f));
        workdayLabel.setForeground(MESSAGE);
        toolbar.add(searchField, "cell 0 1, growx");
        toolbar.add(workdayLabel, "cell 1 0, growx");
        toolbar.add(workdayCombo, "cell 1 1, growx");
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                searchAction.accept(searchField.getText());
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                searchAction.accept(searchField.getText());
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                searchAction.accept(searchField.getText());
            }
        });
        return toolbar;
    }

    private JPanel footer() {
        JPanel footer = new JPanel(new MigLayout("insets 0", "[grow,fill]8[]4[]4[]", "[]"));
        footer.add(resultsLabel, "growx");
        footer.add(previousButton);
        footer.add(pageNumbers);
        footer.add(nextButton);
        previousButton.addActionListener(event -> pageAction.accept(model.pageNumber() - 1));
        nextButton.addActionListener(event -> pageAction.accept(model.pageNumber() + 1));
        return footer;
    }

    private JPanel addBar() {
        JPanel bar = new JPanel(new MigLayout("insets 0", "[grow,fill][]", "[]"));
        bar.add(new JLabel(), "growx");
        bar.add(addButton);
        addButton.addActionListener(event -> addAction.run());
        return bar;
    }

    private void wireComboActions() {
        workdayCombo.addActionListener(event -> {
            if (!rebuilding)
                workdayTypeAction.accept(selectedWorkdayType());
        });
    }

    private void refresh() {
        tableModel.setEmployees(model.employees());
        Optional<String> error = model.error();
        if (error.isPresent()) {
            resultsLabel.setText(error.get());
            resultsLabel.setForeground(ERROR);
        } else if (model.totalElements() == 0) {
            resultsLabel.setText(Messages.text("list.empty"));
            resultsLabel.setForeground(MESSAGE);
        } else {
            resultsLabel.setText(Messages.format("list.pagination", model.firstResult(), model.lastResult(),
                    model.totalElements()));
            resultsLabel.setForeground(MESSAGE);
        }
        pageLabel.setText(Messages.format("list.pagination.page", model.pageNumber() + 1,
                Math.max(1, model.totalPages())));
        previousButton.setEnabled(model.hasPrevious());
        nextButton.setEnabled(model.hasNext());
        rebuildPageNumbers();
        table.getTableHeader().repaint();
    }

    private void rebuildPageNumbers() {
        pageNumbers.removeAll();
        pageNumbers.add(pageLabel);
        int total = Math.max(1, model.totalPages());
        int current = model.pageNumber() + 1;
        int previous = 0;
        for (int page : visiblePages(current, total)) {
            if (previous > 0 && page - previous > 1)
                pageNumbers.add(pageGap());
            pageNumbers.add(pageButton(page));
            previous = page;
        }
        pageNumbers.revalidate();
        pageNumbers.repaint();
    }

    /**
     * The first page, the last one and the window of pages around the current one.
     */
    private static List<Integer> visiblePages(int current, int total) {
        List<Integer> pages = new ArrayList<>();
        pages.add(1);
        for (int page = current - PAGE_WINDOW; page <= current + PAGE_WINDOW; page++)
            if (page > 1 && page < total)
                pages.add(page);
        if (total > 1)
            pages.add(total);
        return pages;
    }

    /**
     * A small square button that jumps to the given page, disabled when it is the
     * current one.
     */
    private JButton pageButton(int page) {
        JButton button = new JButton(String.valueOf(page));
        int side = button.getPreferredSize().height;
        button.setMargin(new Insets(0, 0, 0, 0));
        button.setPreferredSize(new Dimension(side, side));
        button.setEnabled(page != model.pageNumber() + 1);
        button.addActionListener(event -> pageAction.accept(page - 1));
        return button;
    }

    /** The mark of the pages that are not shown between two page numbers. */
    private static JLabel pageGap() {
        JLabel gap = new JLabel(ELLIPSIS);
        gap.setForeground(MESSAGE);
        return gap;
    }

    private void rebuild(JComboBox<String> combo, String[] keys, int selected) {
        rebuilding = true;
        DefaultComboBoxModel<String> comboModel = new DefaultComboBoxModel<>();
        for (String key : keys)
            comboModel.addElement(Messages.text(key));
        combo.setModel(comboModel);
        combo.setSelectedIndex(selected);
        rebuilding = false;
    }

    private Optional<WorkdayType> selectedWorkdayType() {
        return switch (workdayCombo.getSelectedIndex()) {
            case 1 -> Optional.of(WorkdayType.FULL_TIME);
            case 2 -> Optional.of(WorkdayType.PART_TIME);
            default -> Optional.empty();
        };
    }

    /**
     * The sortable column of a table column, or {@code null} if it is not sortable.
     */
    private EmployeeCriteria.SortableColumns sortableColumn(int column) {
        return switch (column) {
            case 0 -> EmployeeCriteria.SortableColumns.NIF;
            case 1 -> EmployeeCriteria.SortableColumns.SURNAME;
            case 2 -> EmployeeCriteria.SortableColumns.NAME;
            case 3 -> EmployeeCriteria.SortableColumns.EMAIL;
            default -> null;
        };
    }

    /** Clicks a column header to sort by it, toggling the direction. */
    private void clickOnHeader(MouseEvent event) {
        int column = table.getTableHeader().columnAtPoint(event.getPoint());
        EmployeeCriteria.SortableColumns sortable = sortableColumn(column);
        if (sortable == null)
            return;
        boolean ascending = sortable != model.criteria().getSort() || !model.criteria().isAscending();
        sortAction.accept(sortable, ascending);
    }

    /** Width of each action button, so both fill the actions column. */
    private int buttonWidth() {
        return Math.max(0, (table.getColumnModel().getColumn(ACTIONS_COLUMN).getWidth() - GAP - 2 * PAD) / 2);
    }

    /**
     * Locates the button of the actions column under the pointer.
     *
     * @param event mouse event over the table.
     * @return the button of the actions column under the pointer, or
     *         {@link #NO_ACTION} when there is none.
     */
    private ActionPoint actionAt(MouseEvent event) {
        int row = table.rowAtPoint(event.getPoint());
        int column = table.columnAtPoint(event.getPoint());
        if (row < 0 || column != ACTIONS_COLUMN)
            return NO_ACTION;
        Rectangle cell = table.getCellRect(row, column, true);
        int x = event.getX() - cell.x;
        int width = buttonWidth();
        if (x >= PAD && x < PAD + width)
            return new ActionPoint(row, Action.EDIT);
        if (x >= PAD + width + GAP && x < PAD + width + GAP + width)
            return new ActionPoint(row, Action.DELETE);
        return NO_ACTION;
    }

    /** Highlights the button of the actions column under the pointer. */
    private void setHovered(ActionPoint point) {
        if (point.equals(hoveredAction))
            return;
        hoveredAction = point;
        if (!point.equals(pressedAction))
            pressedAction = NO_ACTION;
        table.repaint();
    }

    /** Highlights the button of the actions column that is being pressed. */
    private void setPressed(ActionPoint point) {
        if (point.equals(pressedAction))
            return;
        pressedAction = point;
        table.repaint();
    }

    /** Runs the action of the button of the actions column that was clicked. */
    private void clickOnActions(MouseEvent event) {
        ActionPoint point = actionAt(event);
        if (point.action() == Action.EDIT)
            editAction.accept(tableModel.employeeAt(point.row()));
        else if (point.action() == Action.DELETE)
            deleteAction.accept(tableModel.employeeAt(point.row()));
    }

    /** Table model of the employee list. */
    private final class EmployeeTableModel extends AbstractTableModel {
        private static final long serialVersionUID = 1L;
        private static final String[] COLUMNS = { "list.column.nif", "list.column.surname", "list.column.name",
                "list.column.email" };

        private List<Employee> employees = List.of();

        void setEmployees(List<Employee> employees) {
            this.employees = List.copyOf(employees);
            fireTableDataChanged();
        }

        Employee employeeAt(int row) {
            return row >= 0 && row < employees.size() ? employees.get(row) : null;
        }

        @Override
        public int getRowCount() {
            return employees.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMNS.length + 1;
        }

        @Override
        public String getColumnName(int column) {
            return column == ACTIONS_COLUMN ? "" : Messages.text(COLUMNS[column]);
        }

        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {
            Employee employee = employees.get(rowIndex);
            return switch (columnIndex) {
                case 0 -> employee.getNif();
                case 1 -> employee.getSurname();
                case 2 -> employee.getName();
                case 3 -> employee.getEmail();
                default -> employee;
            };
        }
    }

    /** Renders the text cells with a small margin at the edges of the table. */
    private final class CellRenderer extends DefaultTableCellRenderer {
        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            setBorder(BorderFactory.createEmptyBorder(0, CELL_PADDING, 0, CELL_PADDING));
            return this;
        }
    }

    /** Renders the edit and delete buttons of a row. */
    private final class ActionsRenderer implements TableCellRenderer {
        private final JPanel panel = new JPanel(null);
        private final JButton edit = new JButton();
        private final JButton delete = new JButton();

        ActionsRenderer() {
            panel.setOpaque(false);
            panel.add(edit);
            panel.add(delete);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                boolean hasFocus, int row, int column) {
            edit.setText(Messages.text("list.action.edit"));
            delete.setText(Messages.text("list.action.delete"));
            highlight(edit, Action.EDIT, row);
            highlight(delete, Action.DELETE, row);
            int width = buttonWidth();
            edit.setBounds(PAD, (ROW_HEIGHT - BUTTON_HEIGHT) / 2, width, BUTTON_HEIGHT);
            delete.setBounds(PAD + width + GAP, (ROW_HEIGHT - BUTTON_HEIGHT) / 2, width, BUTTON_HEIGHT);
            return panel;
        }

        /**
         * Paints a button of the row as the button of the table under the pointer,
         * with the same look of a hovered and pressed button of the application.
         */
        private void highlight(JButton button, Action action, int row) {
            ActionPoint point = new ActionPoint(row, action);
            button.getModel().setRollover(point.equals(hoveredAction));
            button.getModel().setPressed(point.equals(pressedAction));
        }
    }

    /** Buttons of the actions column of a row of the table. */
    private enum Action {
        NONE, EDIT, DELETE
    }

    /** Button of the actions column of a row of the table. */
    private record ActionPoint(int row, Action action) {
    }

    /** Header of the table, with sort arrow justified to the right. */
    private final class SortHeaderRenderer extends DefaultTableCellRenderer {
        private static final long serialVersionUID = 1L;

        private String arrowText;
        private boolean rightGridLine;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            setBackground(table.getTableHeader().getBackground());
            setForeground(table.getTableHeader().getForeground());
            setFont(getFont().deriveFont(Font.BOLD));
            setHorizontalAlignment(column == ACTIONS_COLUMN ? SwingConstants.CENTER : SwingConstants.LEFT);
            setBorder(BorderFactory.createEmptyBorder(0, CELL_PADDING, 0, CELL_PADDING));
            rightGridLine = column < table.getColumnCount() - 1;
            EmployeeCriteria.SortableColumns sortable = sortableColumn(column);
            arrowText = sortable != null && sortable == model.criteria().getSort()
                    ? (model.criteria().isAscending() ? ARROW_UP : ARROW_DOWN)
                    : null;
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            g.setColor(GRID);
            g.drawLine(0, getHeight() - 1, getWidth() - 1, getHeight() - 1);
            if (rightGridLine)
                g.drawLine(getWidth() - 1, 0, getWidth() - 1, getHeight() - 1);
            if (arrowText == null)
                return;
            FontMetrics metrics = g.getFontMetrics(getFont());
            int arrowX = getWidth() - getInsets().right - metrics.stringWidth(arrowText);
            int arrowY = getInsets().top + (getHeight() - getInsets().top - getInsets().bottom
                    + metrics.getAscent() - metrics.getDescent()) / 2;
            g.setColor(getForeground());
            g.drawString(arrowText, arrowX, arrowY);
        }
    }
}
