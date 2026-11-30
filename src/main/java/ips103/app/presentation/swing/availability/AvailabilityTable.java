package ips103.app.presentation.swing.availability;

import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

import ips103.app.domain.value.AvailabilityStatus;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.availability.EmployeeAvailability;

/** Table of employees grouped under headings, with their shift and status. */
public final class AvailabilityTable extends JTable {
    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:mm");
    private static final Color HEADING = new Color(0xF2F1EC);

    /** A row: a group heading (employee null) or an employee of the group above. */
    public record Row(String heading, EmployeeAvailability employee) {
        public static Row heading(String text) {
            return new Row(text, null);
        }

        public static Row of(EmployeeAvailability employee) {
            return new Row(null, employee);
        }

        public boolean isHeading() {
            return employee == null;
        }
    }

    private final RowModel rows = new RowModel();
    private Runnable openAction = () -> {
    };

    public AvailabilityTable() {
        setModel(rows);
        setRowHeight(28);
        setFillsViewportHeight(true);
        setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        getTableHeader().setReorderingAllowed(false);
        setDefaultRenderer(Object.class, new Renderer());
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                if (event.getClickCount() == 2 && selectedEmployee().isPresent())
                    openAction.run();
            }
        });
    }

    public void setRows(List<Row> newRows) {
        rows.setRows(newRows);
    }

    /** Action to run when an employee is opened with a double click. */
    public void setOpenAction(Runnable action) {
        openAction = action;
    }

    /** @return the employee of the selected row, empty for a heading or no selection. */
    public Optional<EmployeeAvailability> selectedEmployee() {
        int row = getSelectedRow();
        if (row < 0)
            return Optional.empty();
        return Optional.ofNullable(rows.list.get(convertRowIndexToModel(row)).employee());
    }

    public void retranslate() {
        rows.fireTableStructureChanged();
    }

    static String symbol(AvailabilityStatus status) {
        return switch (status) {
            case WORKING -> "\u25CF";
            case NOT_WORKING -> "\u25CB";
            case ON_HOLIDAY -> "\u2715";
        };
    }

    static Color color(AvailabilityStatus status) {
        return switch (status) {
            case WORKING -> new Color(0x2E7D4F);
            case NOT_WORKING -> new Color(0x5A5953);
            case ON_HOLIDAY -> new Color(0x8A4A07);
        };
    }

    private static final class RowModel extends AbstractTableModel {
        private static final long serialVersionUID = 1L;
        private static final String[] COLUMNS = { "availability.column.employee", "availability.column.shift",
                "availability.column.status" };
        private List<Row> list = List.of();

        void setRows(List<Row> newRows) {
            list = List.copyOf(newRows);
            fireTableDataChanged();
        }

        @Override
        public int getRowCount() {
            return list.size();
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
        public Object getValueAt(int rowIndex, int column) {
            Row row = list.get(rowIndex);
            if (row.isHeading())
                return column == 0 ? row.heading() : "";
            EmployeeAvailability availability = row.employee();
            return switch (column) {
                case 0 -> availability.employee().getName() + " " + availability.employee().getSurname();
                case 1 -> availability.shift() == null ? "\u2014"
                        : availability.shift().getStart().format(HOUR) + " \u2013 "
                                + availability.shift().getEnd().format(HOUR);
                default -> availability.status();
            };
        }
    }

    private final class Renderer extends DefaultTableCellRenderer {
        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                boolean focused, int row, int column) {
            super.getTableCellRendererComponent(table, value, selected, focused, row, column);
            Row data = rows.list.get(convertRowIndexToModel(row));
            setFont(table.getFont().deriveFont(data.isHeading() ? Font.BOLD : Font.PLAIN));
            if (!selected) {
                setBackground(data.isHeading() ? HEADING : table.getBackground());
                setForeground(table.getForeground());
            }
            if (value instanceof AvailabilityStatus status) {
                setText(symbol(status) + "  " + Messages.text("availability.status." + status.name()));
                if (!selected)
                    setForeground(color(status));
            }
            return this;
        }
    }
}