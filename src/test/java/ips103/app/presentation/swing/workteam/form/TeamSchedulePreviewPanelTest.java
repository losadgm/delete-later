package ips103.app.presentation.swing.workteam.form;

import static org.junit.jupiter.api.Assertions.*;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.Schedule;
import ips103.app.domain.entity.WorkPeriod;
import ips103.app.presentation.utils.i18n.Messages;

class TeamSchedulePreviewPanelTest {
    @Test
    void updatesCoverageOnAdditionAndRemovalAndTranslatesExistingValues() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Locale original = Messages.locale();
            try {
                Messages.setLocale(Locale.ENGLISH);
                var panel = new TeamSchedulePreviewPanel();
                var schedules = Map.of("Ana", schedule(8, 12), "Luis", schedule(12, 20));
                panel.setSchedules(List.of("Ana", "Luis"), schedules);
                assertEquals("08:00\u201320:00", panel.table().getValueAt(0, 1));
                assertEquals("Fully covered", panel.table().getValueAt(0, 2));
                panel.setSchedules(List.of("Ana"), schedules);
                assertEquals("12:00\u201320:00", panel.table().getValueAt(0, 2));
                Messages.setLocale(Locale.forLanguageTag("es"));
                panel.retranslate();
                assertEquals("Lunes", panel.table().getValueAt(0, 0));
                assertEquals("Descanso", TeamSchedulePreviewPanel.memberDetails(new Schedule())
                        .split(": ")[1].split("\n")[0]);
                panel.setSchedules(List.of("Missing"), schedules);
                assertEquals(Messages.text("workTeam.schedule.unavailable"), panel.table().getValueAt(0, 2));
            } finally {
                Messages.setLocale(original);
            }
        });
    }

    @Test
    void selectionEventsDrivePreviewAndExpandableDetailsWithoutEditing() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var members = new TeamSelectionPanel("workTeam.new.members", "workTeam.new.members.search");
            var preview = new TeamSchedulePreviewPanel();
            var schedules = Map.of("Ana", schedule(8, 20));
            var changes = new AtomicInteger();
            members.setSuggestions(List.of("Ana"));
            members.setItemDetails(item -> TeamSchedulePreviewPanel.memberDetails(schedules.get(item)));
            members.setSelectionChangedAction(() -> {
                changes.incrementAndGet();
                preview.setSchedules(members.selectedItems(), schedules);
            });
            members.searchField().setText("Ana");
            members.addButton().doClick();
            assertEquals(1, changes.get());
            assertEquals("08:00\u201320:00", preview.table().getValueAt(0, 1));
            JPanel row = (JPanel) members.selectedRows().getComponent(0);
            ((JToggleButton) row.getComponent(1)).doClick();
            row = (JPanel) members.selectedRows().getComponent(0);
            JTextArea details = (JTextArea) row.getComponent(2);
            assertFalse(details.isEditable());
            assertTrue(details.getText().contains("08:00\u201320:00"));
            ((JButton) members.selectedRows().getComponent(1)).doClick();
            assertEquals(2, changes.get());
            assertEquals("08:00\u201320:00", preview.table().getValueAt(0, 2));
            members.setSelectedItems(List.of("Ana"));
            assertEquals(3, changes.get());
        });
    }

    private static Schedule schedule(int start, int end) {
        Schedule schedule = new Schedule();
        schedule.setPeriods(List.of(new WorkPeriod(0, 0, 0, DayOfWeek.MONDAY,
                LocalTime.of(start, 0), LocalTime.of(end, 0))));
        return schedule;
    }
}
