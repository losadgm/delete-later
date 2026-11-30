package ips103.app.service.dashboard.impl.command.utils;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import ips103.app.domain.entity.Ticket;
import ips103.app.domain.value.TicketStatus;
import ips103.app.domain.value.TicketType;
import ips103.app.service.dashboard.ClubDashboardService.TicketStats;

/** Measures the tickets opened and closed over some days, and the ones unresolved now. */
public final class TicketReport {
    /** The states of a ticket that still needs resolving. */
    private static final Set<TicketStatus> UNRESOLVED = EnumSet.complementOf(EnumSet.of(TicketStatus.CLOSED));

    private TicketReport() {
    }

    /**
     * Counts the tickets.
     *
     * @param opened     the tickets opened within the range.
     * @param closed     how many tickets were closed within the range.
     * @param unresolved the tickets not closed now.
     * @param atEnd      how many tickets were waiting to be resolved when the range ended.
     * @return the tickets opened by type, closed, and unresolved by state.
     */
    public static TicketStats of(List<Ticket> opened, int closed, List<Ticket> unresolved, int atEnd) {
        assert opened != null && unresolved != null : "the tickets are needed";
        return new TicketStats(count(opened, TicketType.class, EnumSet.allOf(TicketType.class), Ticket::getType),
                closed, count(unresolved, TicketStatus.class, UNRESOLVED, Ticket::getStatus), atEnd);
    }

    /** How many tickets fall under each key, every key included. */
    private static <K extends Enum<K>> Map<K, Integer> count(List<Ticket> tickets, Class<K> type, Set<K> keys,
            Function<Ticket, K> keyOf) {
        Map<K, Integer> counts = new EnumMap<>(type);
        keys.forEach(key -> counts.put(key, 0));
        tickets.forEach(ticket -> counts.merge(keyOf.apply(ticket), 1, Integer::sum));
        return counts;
    }
}
