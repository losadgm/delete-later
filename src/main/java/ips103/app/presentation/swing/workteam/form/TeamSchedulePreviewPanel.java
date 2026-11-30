package ips103.app.presentation.swing.workteam.form;

import java.time.DayOfWeek;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

import ips103.app.domain.entity.Schedule;
import ips103.app.domain.entity.WorkPeriod;
import ips103.app.domain.validation.WorkTeamCoveragePolicy;
import ips103.app.domain.validation.WorkTeamCoveragePolicy.Interval;
import ips103.app.presentation.utils.i18n.Messages;
import net.miginfocom.swing.MigLayout;

/** Compact, read-only preview of the selected members' weekly coverage. */
final class TeamSchedulePreviewPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private final DefaultTableModel rows = new DefaultTableModel(0, 3) {
        private static final long serialVersionUID = 1L;

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(rows) {
        private static final long serialVersionUID = 1L;

        @Override
        public String getToolTipText(java.awt.event.MouseEvent event) {
            int row = rowAtPoint(event.getPoint());
            int column = columnAtPoint(event.getPoint());
            return row < 0 || column < 0 ? null : String.valueOf(getValueAt(row, column));
        }
    };
    private List<String> members = List.of();
    private Map<String, Schedule> schedules = Map.of();

    TeamSchedulePreviewPanel() {
        super(new MigLayout("fill, insets 8", "[grow,fill]", "[grow,fill]"));
        table.setRowHeight(23);
        table.setFocusable(false);
        table.setRowSelectionAllowed(false);
        table.getTableHeader().setReorderingAllowed(false);
        JScrollPane scroll = new JScrollPane(table);
        add(scroll, "grow, h 164!");
        retranslate();
    }

    void setSchedules(List<String> selected, Map<String, Schedule> loaded) {
        members = List.copyOf(selected);
        schedules = Map.copyOf(loaded);
        retranslate();
    }

    void retranslate() {
        setBorder(BorderFactory.createTitledBorder(Messages.text("workTeam.schedule.title")));
        rows.setColumnIdentifiers(new String[] { Messages.text("workTeam.schedule.day"),
                Messages.text("workTeam.schedule.coverage"), Messages.text("workTeam.schedule.gaps") });
        rows.setRowCount(0);
        List<Schedule> selected = members.stream().filter(schedules::containsKey).map(schedules::get).toList();
        boolean incomplete = !schedules.keySet().containsAll(members);
        for (DayOfWeek day : DayOfWeek.values()) {
            if (day == DayOfWeek.SUNDAY)
                continue;
            var coverage = WorkTeamCoveragePolicy.coverage(selected, day);
            rows.addRow(new Object[] { dayName(day),
                    incomplete ? Messages.text("workTeam.schedule.unavailable")
                            : coverage.covered().isEmpty() ? Messages.text("workTeam.schedule.none")
                                    : intervals(coverage.covered()),
                    incomplete ? Messages.text("workTeam.schedule.unavailable")
                            : coverage.gaps().isEmpty() ? Messages.text("workTeam.schedule.complete")
                                    : intervals(coverage.gaps()) });
        }
        table.getColumnModel().getColumn(0).setPreferredWidth(90);
        table.getColumnModel().getColumn(1).setPreferredWidth(260);
        table.getColumnModel().getColumn(2).setPreferredWidth(240);
    }

    static String memberDetails(Schedule schedule) {
        if (schedule == null)
            return Messages.text("workTeam.schedule.unavailable");
        return java.util.Arrays.stream(DayOfWeek.values()).filter(day -> day != DayOfWeek.SUNDAY)
                .map(day -> {
                    String periods = schedule.getPeriods().stream()
                            .filter(period -> period != null && period.getDay() == day && period.validate().isValid())
                            .sorted(java.util.Comparator.comparing(WorkPeriod::getStart))
                            .map(period -> timeRange(period.getStart(), period.getEnd()))
                            .collect(Collectors.joining(", "));
                    return dayName(day) + ": " + (periods.isEmpty() ? Messages.text("workTeam.schedule.off") : periods);
                }).collect(Collectors.joining("\n"));
    }

    private static String dayName(DayOfWeek day) {
        return Messages.text("day." + day.name().toLowerCase(Locale.ROOT));
    }

    private static String intervals(List<Interval> intervals) {
        return intervals.stream().map(interval -> timeRange(interval.start(), interval.end()))
                .collect(Collectors.joining(", "));
    }

    private static String timeRange(java.time.LocalTime start, java.time.LocalTime end) {
        return start.format(TIME) + "\u2013" + end.format(TIME);
    }

    JTable table() {
        return table;
    }
}
