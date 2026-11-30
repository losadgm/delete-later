package ips103.app.service.dashboard.impl.command.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.Ticket;
import ips103.app.domain.value.TicketStatus;
import ips103.app.domain.value.TicketType;
import ips103.app.service.dashboard.ClubDashboardService.TicketStats;

class TicketReportTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 2, 10, 0);

    @Test
    void countsTheTicketsOpenedByTypeEveryTypeIncluded() {
        TicketStats stats = TicketReport.of(List.of(ticket(TicketType.PLATFORM, TicketStatus.OPEN),
                ticket(TicketType.PLATFORM, TicketStatus.CLOSED), ticket(TicketType.POOL_WATER, TicketStatus.OPEN)),
                1, List.of(), 0);

        assertEquals(Map.of(TicketType.INSTALLATIONS, 0, TicketType.PLATFORM, 2, TicketType.ECONOMIC_ISSUES, 0,
                TicketType.OTHERS, 0, TicketType.POOL_WATER, 1), stats.openedByType());
        assertEquals(3, stats.opened());
        assertEquals(1, stats.closed());
    }

    @Test
    void countsTheUnresolvedTicketsByStateWithoutTheClosedOnes() {
        TicketStats stats = TicketReport.of(List.of(), 0, List.of(ticket(TicketType.OTHERS, TicketStatus.OPEN),
                ticket(TicketType.OTHERS, TicketStatus.ASSIGNED), ticket(TicketType.OTHERS, TicketStatus.OPEN)), 3);

        assertEquals(List.of(TicketStatus.OPEN, TicketStatus.ASSIGNED, TicketStatus.PENDING_RESPONSE),
                List.copyOf(stats.unresolvedByStatus().keySet()), "every state that still needs resolving, in order");
        assertEquals(List.of(2, 1, 0), List.copyOf(stats.unresolvedByStatus().values()));
        assertEquals(3, stats.unresolved());
    }

    private static Ticket ticket(TicketType type, TicketStatus status) {
        return new Ticket(0, 0, 1, type, "Something broke.", status, 1, status == TicketStatus.OPEN ? null : 1L,
                NOW.toLocalDate(), NOW, NOW);
    }
}
