package ips103.app.persistence.sql.impl.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.Ticket;
import ips103.app.domain.entity.TicketComment;
import ips103.app.domain.entity.TicketHistoryEntry;
import ips103.app.domain.value.TicketCommentType;
import ips103.app.domain.value.TicketStatus;
import ips103.app.domain.value.TicketType;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.utils.Database;

/**
 * Integration tests of the ticket gateways against the database.
 */
class TicketGatewayTest {
    private Database database;
    private Connection connection;
    private TicketGateway tickets;
    private TicketCommentGateway comments;

    @BeforeEach
    void createTheDatabase() {
        database = new Database();
        database.createDatabase();
        database.loadData();
        connection = database.getConnection();
        tickets = new TicketGateway();
        comments = new TicketCommentGateway();
    }

    @AfterEach
    void closeTheConnection() throws Exception {
        if (connection != null)
            connection.close();
    }

    @Test
    void storesAndReadsTheDatesOfTheTicket() {
        Ticket ticket = ticket();

        long id = tickets.insert(connection, ticket);

        Ticket found = tickets.findById(connection, id).orElseThrow();

        assertEquals(1, found.getVersion(), "the insert assigns the initial version");
        assertEquals(TicketType.INSTALLATIONS, found.getType());
        assertEquals(TicketStatus.OPEN, found.getStatus());
        assertEquals(ticket.getOpenedOn(), found.getOpenedOn());
        assertEquals(ticket.getCreatedAt().withNano(0), found.getCreatedAt().withNano(0));
        assertEquals(ticket.getUpdatedAt().withNano(0), found.getUpdatedAt().withNano(0));
    }

    @Test
    void updatesTheStatusAndKeepsTheOptimisticLock() {
        long id = tickets.insert(connection, ticket());
        Ticket stored = tickets.findById(connection, id).orElseThrow();
        Ticket stale = tickets.findById(connection, id).orElseThrow();
        stored.setStatus(TicketStatus.ASSIGNED);
        stored.setAssigneeId(1L);
        stored.setUpdatedAt(stored.getUpdatedAt().plusMinutes(1));

        tickets.update(connection, stored);

        Ticket found = tickets.findById(connection, id).orElseThrow();
        assertEquals(TicketStatus.ASSIGNED, found.getStatus());
        assertEquals(1L, found.getAssigneeId());
        assertEquals(2, found.getVersion());

        stale.setStatus(TicketStatus.CLOSED);
        assertThrows(PersistenceException.class, () -> tickets.update(connection, stale),
                "the update fails if the ticket changed since it was read");
    }

    @Test
    void listsTheTicketsOfTheEmployeeAndTheirComments() {
        long id = tickets.insert(connection, ticket());
        Ticket stored = tickets.findById(connection, id).orElseThrow();
        stored.setStatus(TicketStatus.ASSIGNED);
        stored.setAssigneeId(1L);
        stored.setUpdatedAt(stored.getUpdatedAt().plusMinutes(1));
        tickets.update(connection, stored);

        assertEquals(List.of(id), ids(tickets.findByAssignee(connection, 1)));
        assertEquals(List.of(id), ids(tickets.findByAuthorOrReporter(connection, 1)));

        comments.insert(connection, new TicketComment(0, id, 1, TicketCommentType.COMMENT, "A comment",
                LocalDateTime.now()));

        assertEquals(1, comments.findByTicket(connection, id).size());
        assertEquals("A comment", comments.findByTicket(connection, id).get(0).getText());
    }

    @Test
    void listsTheTicketsAnEmployeeReportedAsADuplicate() {
        long id = tickets.insert(connection, ticket());
        tickets.insertReporter(connection, id, 1);

        assertTrue(tickets.isReporter(connection, id, 1));
        assertEquals(List.of(id), ids(tickets.findByAuthorOrReporter(connection, 1)));
    }

    private static List<Long> ids(List<Ticket> tickets) {
        return tickets.stream().map(Ticket::getId).toList();
    }

    @Test
    void findsTheTicketsThatAreNotClosed() {
        long open = tickets.insert(connection, ticket());
        Ticket closed = ticket();
        closed.setType(TicketType.PLATFORM);
        closed.setStatus(TicketStatus.CLOSED);
        closed.setAssigneeId(1L);
        tickets.insert(connection, closed);

        assertEquals(List.of(open), tickets.findUnclosed(connection).stream().map(Ticket::getId).toList());
    }

    @Test
    void findsTheTicketsOpenedWithinSomeDays() {
        LocalDate monday = LocalDate.of(2026, 11, 2);
        tickets.insert(connection, ticketOpenedOn(monday.minusDays(1), TicketType.INSTALLATIONS));
        long first = tickets.insert(connection, ticketOpenedOn(monday, TicketType.INSTALLATIONS));
        long last = tickets.insert(connection, ticketOpenedOn(monday.plusDays(6), TicketType.PLATFORM));
        tickets.insert(connection, ticketOpenedOn(monday.plusDays(7), TicketType.INSTALLATIONS));

        List<Ticket> opened = tickets.findOpenedBetween(connection, monday, monday.plusDays(6));

        assertEquals(List.of(first, last), opened.stream().map(Ticket::getId).toList(), "both ends are included");
    }

    @Test
    void countsTheTicketsClosedWithinSomeDaysByTheirHistory() {
        LocalDate monday = LocalDate.of(2026, 11, 2);
        TicketHistoryGateway history = new TicketHistoryGateway();
        long early = tickets.insert(connection, ticketOpenedOn(monday, TicketType.INSTALLATIONS));
        long late = tickets.insert(connection, ticketOpenedOn(monday, TicketType.PLATFORM));
        long after = tickets.insert(connection, ticketOpenedOn(monday, TicketType.OTHERS));
        history.insert(connection, statusChange(early, TicketStatus.ASSIGNED, monday.atTime(9, 0)));
        history.insert(connection, statusChange(early, TicketStatus.CLOSED, monday.atStartOfDay()));
        history.insert(connection, statusChange(late, TicketStatus.CLOSED, monday.plusDays(6).atTime(23, 59, 59)));
        history.insert(connection, statusChange(after, TicketStatus.CLOSED, monday.plusDays(7).atStartOfDay()));

        assertEquals(2, history.countClosedBetween(connection, monday, monday.plusDays(6)));
    }

    @Test
    void countsTheTicketsStillWaitingAtAMoment() {
        LocalDateTime end = LocalDate.of(2026, 11, 9).atStartOfDay();
        TicketHistoryGateway history = new TicketHistoryGateway();
        tickets.insert(connection, ticketCreatedAt(end.minusDays(2)));
        long closedBefore = tickets.insert(connection, ticketCreatedAt(end.minusDays(3)));
        long closedAfter = tickets.insert(connection, ticketCreatedAt(end.minusDays(1)));
        tickets.insert(connection, ticketCreatedAt(end.plusHours(1)));
        close(closedBefore, end.minusDays(1));
        close(closedAfter, end.plusDays(2));
        history.insert(connection, statusChange(closedBefore, TicketStatus.CLOSED, end.minusDays(1)));
        history.insert(connection, statusChange(closedAfter, TicketStatus.CLOSED, end.plusDays(2)));

        assertEquals(2, tickets.countUnresolvedAt(connection, end),
                "the one still open and the one closed later; not the one closed before nor the one opened later");
        assertEquals(2, tickets.countUnresolvedAt(connection, end.plusDays(3)),
                "the one still open and the one opened later, once both closed ones are closed");
    }

    private void close(long id, LocalDateTime at) {
        Ticket ticket = tickets.findById(connection, id).orElseThrow();
        ticket.setStatus(TicketStatus.CLOSED);
        ticket.setAssigneeId(1L);
        ticket.setUpdatedAt(at);
        tickets.update(connection, ticket);
    }

    private static Ticket ticketCreatedAt(LocalDateTime at) {
        Ticket ticket = ticket();
        ticket.setOpenedOn(at.toLocalDate());
        ticket.setCreatedAt(at);
        ticket.setUpdatedAt(at);
        return ticket;
    }

    private static Ticket ticketOpenedOn(LocalDate day, TicketType type) {
        Ticket ticket = ticket();
        ticket.setType(type);
        ticket.setOpenedOn(day);
        return ticket;
    }

    private static TicketHistoryEntry statusChange(long ticketId, TicketStatus status, LocalDateTime at) {
        return new TicketHistoryEntry(0, ticketId, 1L, "status", TicketStatus.OPEN.name(), status.name(), at);
    }

    private static Ticket ticket() {
        Ticket ticket = new Ticket();
        ticket.setFacilityId(1);
        ticket.setType(TicketType.INSTALLATIONS);
        ticket.setDescription("The door of the gym does not close properly.");
        ticket.setStatus(TicketStatus.OPEN);
        ticket.setAuthorId(1);
        ticket.setOpenedOn(LocalDate.now());
        ticket.setCreatedAt(LocalDateTime.now());
        ticket.setUpdatedAt(ticket.getCreatedAt());
        return ticket;
    }
}
