package ips103.app.presentation.swing.pass;

import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.List;
import java.util.Map;
import javax.swing.table.AbstractTableModel;
import ips103.app.domain.entity.Pass;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.presentation.utils.i18n.FacilityNames;

/** Read-only historical prices and balance-based state, including exhausted passes. */
public final class PassHistoryTableModel extends AbstractTableModel {
    private static final long serialVersionUID = 1L;
    private List<Pass> passes = List.of();
    private Map<Long, String> facilityNames = Map.of();
    public void show(List<Pass> passes, Map<Long, String> names) {
        this.passes = List.copyOf(passes); facilityNames = Map.copyOf(names); fireTableDataChanged();
    }
    public void retranslate() { fireTableStructureChanged(); }
    @Override public int getRowCount() { return passes.size(); }
    @Override public int getColumnCount() { return 6; }
    @Override public String getColumnName(int column) {
        return Messages.text("passes.column." + column);
    }
    @Override public Object getValueAt(int row, int column) {
        Pass pass = passes.get(row);
        return switch (column) {
            case 0 -> DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Messages.locale()).format(pass.getPurchasedOn());
            case 1 -> pass.getUsesBought();
            case 2 -> pass.getUsesLeft();
            case 3 -> pass.getPaidCents() == null ? Messages.text("passes.unknownPrice") : PassTexts.money(pass.getPaidCents());
            case 4 -> pass.hasUses() ? Messages.text("passes.available") : Messages.text("passes.usedUp");
            case 5 -> facilityNames.containsKey(pass.getFacilityId()) ? FacilityNames.of(facilityNames.get(pass.getFacilityId()))
                    : "#" + pass.getFacilityId();
            default -> throw new IndexOutOfBoundsException(column);
        };
    }
}
