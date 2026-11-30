package ips103.app.presentation.swing.ticket.detail;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.Ticket;
import ips103.app.domain.value.TicketStatus;
import ips103.app.domain.value.TicketType;

/**
 * Unit tests of the state of the ticket detail, without any window.
 *
 * <p>
 * Lo que decide quien puede hacer que es lo unico que la ventana no puede
 * inventarse: si estas reglas se rompen, el autor ve botones que no son suyos o
 * el asignado se queda sin poder cerrar el ticket.
 */
class TicketDetailViewModelTest {

    private static final long AUTHOR = 3;
    private static final long ASSIGNEE = 2;
    private static final long STRANGER = 9;

    @Test
    void theAssigneeActsOnlyWhileTheTicketIsAssigned() {
        TicketDetailViewModel model = model(TicketStatus.ASSIGNED, ASSIGNEE, false);

        assertTrue(model.viewerIsAssignee());
        assertTrue(model.canAct());
        assertFalse(model.canReply(), "quien lo tiene asignado no escribe como el autor");
        assertFalse(model.viewerIsAuthor());
    }

    private static TicketDetailViewModel model(TicketStatus status, long viewer, boolean viewerReported) {
        TicketDetailViewModel model = new TicketDetailViewModel();
        model.setContext(viewer, viewerReported, Map.of(1L, "Pool"), Map.of(AUTHOR, "Ada Admin",
                ASSIGNEE, "Marta Gil"));
        model.setTicket(ticket(status, ASSIGNEE), List.of(), List.of());
        return model;
    }

    private static Ticket ticket(TicketStatus status, Long assignee) {
        Ticket ticket = new Ticket();
        ticket.setId(7);
        ticket.setVersion(0);
        ticket.setFacilityId(1L);
        ticket.setType(TicketType.PLATFORM);
        ticket.setDescription("La depuradora pierde presion.");
        ticket.setStatus(status);
        ticket.setAuthorId(AUTHOR);
        ticket.setAssigneeId(assignee);
        ticket.setOpenedOn(LocalDate.of(2026, 10, 6));
        ticket.setCreatedAt(LocalDateTime.of(2026, 10, 6, 10, 15));
        ticket.setUpdatedAt(LocalDateTime.of(2026, 10, 7, 11, 0));
        return ticket;
    }
}
