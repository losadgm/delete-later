package ips103.app.presentation.swing.ticket.list;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.Ticket;
import ips103.app.domain.value.TicketStatus;
import ips103.app.domain.value.TicketType;
import ips103.app.presentation.swing.ticket.list.TicketsViewModel.Tab;
import ips103.app.presentation.utils.i18n.Messages;

/**
 * Unit tests of the state of the tickets window, without any window.
 */
class TicketsViewModelTest {
    private static final long ME = 1;
    private TicketsViewModel model;

    @BeforeEach
    void setUp() {
        Messages.setLocale(Locale.ENGLISH);
        model = new TicketsViewModel();
        Ticket older = ticket(10, 1, TicketStatus.ASSIGNED, "The pool filter loses pressure", 9);
        Ticket newer = ticket(11, 2, TicketStatus.PENDING_RESPONSE, "Wrong fee charged to member 128", 12);
        Ticket assigned = ticket(12, 1, TicketStatus.CLOSED, "Paper missing in the changing rooms", 8);
        model.setResult(ME, List.of(older, newer), List.of(assigned), Map.of(1L, "Pool", 2L, "Reception"),
                Map.of(ME, "Marta Gil", 2L, "Laura Mendez"), Optional.empty(), LocalDateTime.now());
    }

    @AfterEach
    void backToEnglish() {
        Messages.setLocale(Locale.ENGLISH);
    }

    @Test
    void knowsWhichTicketsAreWaitingForTheReplyOfTheEmployee() {
        assertEquals(List.of(11L), model.waitingForMyReply().stream().map(Ticket::getId).toList());
        assertTrue(model.isMine(model.all(Tab.CREATED).get(0)));
        assertFalse(model.isMine(model.all(Tab.ASSIGNED).get(0)));
    }

    private List<Long> ids(Tab tab) {
        return model.visible(tab).stream().map(Ticket::getId).toList();
    }

    private static Ticket ticket(long id, long facility, TicketStatus status, String description, int hour) {
        LocalDateTime when = LocalDateTime.of(2026, 10, 7, hour, 0);
        return new Ticket(id, 1, facility, TicketType.OTHERS, description, status, ME, 2L, LocalDate.of(2026, 10, 7),
                when, when);
    }
}