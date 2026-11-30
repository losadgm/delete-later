package ips103.app.presentation.swing.ticket;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Map;
import java.util.function.LongFunction;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.TicketHistoryEntry;
import ips103.app.presentation.utils.i18n.Messages;

/**
 * Unit tests of the texts shared by the ticket windows.
 */
class TicketTextsTest {
    private static final LocalDateTime WHEN = LocalDateTime.of(2026, 10, 7, 9, 0);
    private static final Map<Long, String> NAMES = Map.of(1L, "Marta Gil", 2L, "Laura Mendez");
    private static final LongFunction<String> NAME = id -> NAMES.getOrDefault(id, "#" + id);

    @BeforeEach
    @AfterEach
    void backToEnglish() {
        Messages.setLocale(Locale.ENGLISH);
    }

    @Test
    void explainsEachEntryOfTheHistoryInOneLineWithItsDateAndTime() {
        assertEquals("07/10/2026 09:00  ·  Marta Gil opened the ticket. Status: Open",
                TicketTexts.historyLine(entry(1L, "status", null, "OPEN"), NAME));
        assertEquals("07/10/2026 09:00  ·  System (automatic) assigned the ticket to Laura Mendez",
                TicketTexts.historyLine(entry(null, "assignee", null, "2"), NAME));
        assertEquals("07/10/2026 09:00  ·  Laura Mendez asked the author for more details. Status: Assigned -> Pending response",
                TicketTexts.historyLine(entry(2L, "status", "ASSIGNED", "PENDING_RESPONSE"), NAME));
        assertEquals("07/10/2026 09:00  ·  Marta Gil answered the request for details. Status: Pending response -> Assigned",
                TicketTexts.historyLine(entry(1L, "status", "PENDING_RESPONSE", "ASSIGNED"), NAME));
        assertEquals("07/10/2026 09:00  ·  Laura Mendez closed the ticket. Status: Assigned -> Closed",
                TicketTexts.historyLine(entry(2L, "status", "ASSIGNED", "CLOSED"), NAME));
    }

    @Test
    void translatesTheHistoryToSpanish() {
        Messages.setLocale(Locale.forLanguageTag("es"));

        assertEquals("07/10/2026 09:00  ·  Sistema (automático) asignó el ticket a Laura Mendez",
                TicketTexts.historyLine(entry(null, "assignee", null, "2"), NAME));
    }

    @Test
    void takesTheInitialsOfANameForItsAvatar() {
        assertEquals("MG", TicketTexts.initials("Marta Gil"));
        assertEquals("LM", TicketTexts.initials("  Laura   Mendez Suarez "));
        assertEquals("?", TicketTexts.initials(" "));
    }

    @Test
    void marksTheMnemonicOfAButtonWithAnAmpersand() {
        javax.swing.JButton button = new javax.swing.JButton();

        TicketTexts.label(button, "&New ticket...");

        assertEquals("New ticket...", button.getText());
        assertEquals('N', button.getMnemonic());
    }

    private static TicketHistoryEntry entry(Long who, String field, String oldValue, String newValue) {
        return new TicketHistoryEntry(1, 10, who, field, oldValue, newValue, WHEN);
    }
}