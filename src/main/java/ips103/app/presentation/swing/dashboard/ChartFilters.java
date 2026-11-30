package ips103.app.presentation.swing.dashboard;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Set;

import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;

import ips103.app.domain.value.FacilityType;
import ips103.app.presentation.utils.i18n.Messages;
import net.miginfocom.swing.MigLayout;

/** What the graphs show: the types of facility, and whether the period before is drawn too. */
final class ChartFilters extends JPanel {
    private static final long serialVersionUID = 1L;

    private final JLabel typesLabel = new JLabel();
    private final EnumMap<FacilityType, JCheckBox> types = new EnumMap<>(FacilityType.class);
    private final JCheckBox compare = new JCheckBox();
    private transient Runnable changeAction = () -> {
    };

    /** Creates the filters with every type chosen and nothing compared. */
    ChartFilters() {
        super(new MigLayout("insets 0, fillx", "", "[]"));
        setOpaque(false);
        add(typesLabel, "gapright 8");
        for (FacilityType type : FacilityType.values()) {
            JCheckBox box = new JCheckBox();
            box.setOpaque(false);
            box.setSelected(true);
            box.addActionListener(event -> toggled(box));
            types.put(type, box);
            add(box);
        }
        compare.setOpaque(false);
        compare.addActionListener(event -> changeAction.run());
        add(compare, "pushx, alignx right");
        retranslate();
    }

    /** @param action draws the graphs again, whenever a filter changes. */
    void onChange(Runnable action) {
        assert action != null : "the action cannot be null";
        changeAction = action;
    }

    /** @return the types of facility chosen, one at least. */
    Set<FacilityType> types() {
        Set<FacilityType> chosen = EnumSet.noneOf(FacilityType.class);
        types.forEach((type, box) -> {
            if (box.isSelected())
                chosen.add(type);
        });
        return chosen;
    }

    /** @return whether the period before is drawn beside the one chosen. */
    boolean comparing() {
        return compare.isSelected();
    }

    /** @return the box of a type of facility (for tests). */
    JCheckBox typeBox(FacilityType type) {
        return types.get(type);
    }

    /** @return the box that draws the period before (for tests). */
    JCheckBox compareBox() {
        return compare;
    }

    /** Applies the language in use. */
    void retranslate() {
        typesLabel.setText(Messages.text("dashboard.charts.types"));
        types.forEach((type, box) -> box.setText(Messages.text("facility.type." + type.name())));
        compare.setText(Messages.text("dashboard.charts.compare"));
    }

    /** A type left out unless it was the only one left, which is chosen again. */
    private void toggled(JCheckBox box) {
        if (types().isEmpty()) {
            box.setSelected(true);
            return;
        }
        changeAction.run();
    }
}
