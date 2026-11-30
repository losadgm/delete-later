package ips103.app.presentation.swing.requests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import ips103.app.domain.entity.LeaveRequest;
import ips103.app.domain.value.LeaveRequestStatus;
import ips103.app.domain.value.LeaveRequestType;
import ips103.app.presentation.utils.i18n.Messages;

class RequestTableModelTest {
    private final Locale originalLocale = Messages.locale();

    @AfterEach
    void restoreLocale() {
        Messages.setLocale(originalLocale);
    }

    @ParameterizedTest
    @CsvSource({ "en, Granted, Pending, Denied, Cancel", "es, Concedido, Pendiente, Denegado, Cancelar" })
    void displaysBothCategoriesAndAllStatusesAndOnlyAllowsPendingCancellation(String language,
            String approved, String pending, String denied, String cancel) {
        Messages.setLocale(Locale.forLanguageTag(language));
        var model = new TimeOffRequestView.RequestTableModel();
        var date = LocalDate.of(2027, 3, 2);
        model.setRows(List.of(
                new LeaveRequest(1, 1, 1, date, date, LeaveRequestStatus.APPROVED, LeaveRequestType.PERSONAL),
                new LeaveRequest(2, 1, 1, date, date.plusDays(3), LeaveRequestStatus.PENDING, LeaveRequestType.VACATION),
                new LeaveRequest(3, 1, 1, date, date.plusDays(7), LeaveRequestStatus.DENIED, LeaveRequestType.PERSONAL)));

        assertEquals(4, model.getColumnCount());
        assertEquals("02/03/2027", model.getValueAt(0, 0));
        assertEquals("02/03/2027 - 05/03/2027", model.getValueAt(1, 0));
        assertEquals("P", model.getValueAt(0, 1));
        assertEquals("V", model.getValueAt(1, 1));
        assertEquals(approved, model.getValueAt(0, 2));
        assertEquals(pending, model.getValueAt(1, 2));
        assertEquals(denied, model.getValueAt(2, 2));
        assertEquals("", model.getValueAt(0, 3));
        assertEquals(cancel, model.getValueAt(1, 3));
        assertEquals("", model.getValueAt(2, 3));
        for (int row = 0; row < model.getRowCount(); row++) {
            for (int column = 0; column < 3; column++)
                assertFalse(model.isCellEditable(row, column));
        }
        assertFalse(model.isCellEditable(0, 3));
        assertTrue(model.isCellEditable(1, 3));
        assertFalse(model.isCellEditable(2, 3));

        model.setRows(List.of());
        assertEquals(0, model.getRowCount());
    }
}
