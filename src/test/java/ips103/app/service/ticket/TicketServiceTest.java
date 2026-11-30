package ips103.app.service.ticket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.Ticket;
import ips103.app.domain.entity.TicketHistoryEntry;
import ips103.app.domain.value.TicketStatus;
import ips103.app.domain.value.TicketType;
import ips103.app.persistence.memory.InMemoryCommandExecutor;
import ips103.app.persistence.memory.InMemoryUnitOfWork;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.exceptions.UnexpectedException;
import ips103.app.service.ticket.impl.TicketServiceImpl;

/**
 * Unit tests of the ticket use cases, run against an in-memory driven adapter
 * (no database).
 */
class TicketServiceTest {
    private InMemoryUnitOfWork work;
    private TicketServiceImpl service;
    private long facilityId;

    @BeforeEach
    void setUp() {
        work = new InMemoryUnitOfWork();
        service = new TicketServiceImpl(new InMemoryCommandExecutor(work), Clock.systemDefaultZone());
        facilityId = work.forFacilities().add(facility()).getId();
    }

    @Test
    void opensANewTicket() throws BusinessException {
        Ticket opened = service.openTicket(ticket(1));

        assertTrue(opened.getId() > 0);
        assertEquals(1, opened.getVersion());
        assertEquals(TicketStatus.OPEN, opened.getStatus());
        assertEquals(1, work.forTickets().count());
        assertEquals(1, work.forTickets().historyCount(opened.getId()), "the creation is recorded in the history");
    }

    @Test
    void mergesWithAnAlreadyOpenTicketReportedByAnotherEmployee() throws BusinessException {
        Ticket first = service.openTicket(ticket(1));

        Ticket second = service.openTicket(ticket(2));

        assertEquals(first.getId(), second.getId(), "the second report is merged into the first ticket");
        assertEquals(1, work.forTickets().count(), "no second ticket is created");
        assertEquals(1, work.forTickets().reporterCount(first.getId()));
        assertEquals(1, work.forTickets().commentCount(first.getId()));
    }

    @Test
    void doesNotAddTheAuthorAsAReporterOfTheirOwnTicketAgain() throws BusinessException {
        Ticket first = service.openTicket(ticket(1));

        service.openTicket(ticket(1));

        assertEquals(1, work.forTickets().count());
        assertEquals(0, work.forTickets().reporterCount(first.getId()));
        assertEquals(0, work.forTickets().commentCount(first.getId()));
    }

    @Test
    void rejectsATicketWithABlankDescription() {
        Ticket ticket = ticket(1);
        ticket.setDescription(" ");

        assertThrows(BusinessException.class, () -> service.openTicket(ticket));
        assertEquals(0, work.forTickets().count());
    }

    @Test
    void rejectsATicketWithADescriptionTooLong() {
        Ticket ticket = ticket(1);
        ticket.setDescription("x".repeat(Ticket.MAX_DESCRIPTION_LENGTH + 1));

        assertThrows(BusinessException.class, () -> service.openTicket(ticket));
        assertEquals(0, work.forTickets().count());
    }

    @Test
    void rejectsATicketForAFacilityThatDoesNotExist() {
        Ticket ticket = ticket(1);
        ticket.setFacilityId(99);

        assertThrows(BusinessException.class, () -> service.openTicket(ticket));
        assertEquals(0, work.forTickets().count());
    }

    @Test
    void listsTheTicketsAssignedToAnEmployeeNewestFirst() throws BusinessException {
        Ticket first = assigned(service.openTicket(ticket(1, TicketType.INSTALLATIONS)), 1);
        Ticket second = assigned(service.openTicket(ticket(2, TicketType.PLATFORM)), 1);

        assertEquals(List.of(second.getId(), first.getId()),
                service.listAssignedTickets(1).stream().map(Ticket::getId).toList());
    }

    @Test
    void requestsDetailsAndKeepsTheRequestAsAComment() throws BusinessException {
        Ticket ticket = assigned(service.openTicket(ticket(1, TicketType.INSTALLATIONS)), 1);
        long history = work.forTickets().historyCount(ticket.getId());

        Ticket pending = service.requestDetails(ticket.getId(), 1, "Which door is broken?");

        assertEquals(TicketStatus.PENDING_RESPONSE, pending.getStatus());
        assertEquals(1, work.forTickets().commentCount(ticket.getId()));
        assertEquals(history + 1, work.forTickets().historyCount(ticket.getId()),
                "the status change is recorded in the history");
        assertEquals(1, service.listComments(ticket.getId(), 1).size());
    }

    @Test
    void closesAnAssignedTicketWithAResolution() throws BusinessException {
        Ticket ticket = assigned(service.openTicket(ticket(1, TicketType.INSTALLATIONS)), 1);
        long history = work.forTickets().historyCount(ticket.getId());

        Ticket closed = service.closeTicket(ticket.getId(), 1, "Replaced the door");

        assertEquals(TicketStatus.CLOSED, closed.getStatus());
        assertEquals(history + 1, work.forTickets().historyCount(ticket.getId()),
                "the status change is recorded in the history");
        assertEquals(1, work.forTickets().commentCount(ticket.getId()));
    }

    @Test
    void rejectsChangesOnATicketAssignedToAnotherEmployee() throws BusinessException {
        Ticket ticket = assigned(service.openTicket(ticket(1, TicketType.INSTALLATIONS)), 1);

        assertThrows(BusinessException.class, () -> service.requestDetails(ticket.getId(), 2, "Which door?"));
        assertThrows(BusinessException.class, () -> service.closeTicket(ticket.getId(), 2, "Done"));
    }

    @Test
    void rejectsBlankDetailsAndResolutions() throws BusinessException {
        Ticket ticket = assigned(service.openTicket(ticket(1, TicketType.INSTALLATIONS)), 1);

        assertThrows(BusinessException.class, () -> service.requestDetails(ticket.getId(), 1, " "));
        assertThrows(BusinessException.class, () -> service.closeTicket(ticket.getId(), 1, ""));
    }

    @Test
    void aCommentFromTheAuthorReturnsAPendingTicketToAssigned() throws BusinessException {
        Ticket ticket = assigned(service.openTicket(ticket(1, TicketType.INSTALLATIONS)), 2);
        service.requestDetails(ticket.getId(), 2, "Which door is broken?");
        long history = work.forTickets().historyCount(ticket.getId());

        Ticket returned = service.addComment(ticket.getId(), 1, "The one at the gym.");

        assertEquals(TicketStatus.ASSIGNED, returned.getStatus());
        assertEquals(history + 1, work.forTickets().historyCount(ticket.getId()),
                "the return to ASSIGNED is recorded in the history");
        assertEquals(2, work.forTickets().commentCount(ticket.getId()));
    }

    @Test
    void onlyTheAuthorAndWhoeverReportedTheDuplicateCanComment() throws BusinessException {
        Ticket first = service.openTicket(ticket(1, TicketType.INSTALLATIONS));
        service.openTicket(ticket(2, TicketType.INSTALLATIONS));
        assertEquals(1, service.listComments(first.getId(), 2).size(), "the duplicate report is a comment");

        assertThrows(BusinessException.class, () -> service.addComment(first.getId(), 3, "I have the same problem."));
        service.addComment(first.getId(), 2, "I have the same problem.");

        assertEquals(2, service.listComments(first.getId(), 2).size());
    }

    @Test
    void aClosedTicketAcceptsNoComments() throws BusinessException {
        Ticket ticket = assigned(service.openTicket(ticket(1, TicketType.INSTALLATIONS)), 1);
        service.closeTicket(ticket.getId(), 1, "Replaced the door");

        assertThrows(BusinessException.class, () -> service.addComment(ticket.getId(), 1, "One more thing."));
    }

    @Test
    void listsTheTicketsReportedAsADuplicate() throws BusinessException {
        Ticket first = service.openTicket(ticket(1, TicketType.INSTALLATIONS));
        service.openTicket(ticket(2, TicketType.INSTALLATIONS));

        assertEquals(List.of(first.getId()), service.listMyTickets(2).stream().map(Ticket::getId).toList());
    }

    @Test
    void rejectsAnUpdateOfATicketThatChangedSinceItWasRead() throws BusinessException {
        Ticket ticket = service.openTicket(ticket(1, TicketType.INSTALLATIONS));
        Ticket stale = work.forTickets().findById(ticket.getId()).orElseThrow();
        Ticket current = work.forTickets().findById(ticket.getId()).orElseThrow();
        current.setStatus(TicketStatus.ASSIGNED);
        current.setAssigneeId(1L);
        work.forTickets().update(current);
        stale.setStatus(TicketStatus.CLOSED);

        assertThrows(UnexpectedException.class, () -> work.forTickets().update(stale));
    }
    @Test
    void listsTheHistoryOfATicketOldestFirstForItsAuthorAndAssignee() throws BusinessException {
        Ticket ticket = assigned(service.openTicket(ticket(1, TicketType.INSTALLATIONS)), 2);
        service.requestDetails(ticket.getId(), 2, "Which door is broken?");

        List<TicketHistoryEntry> history = service.listHistory(ticket.getId(), 1);

        assertEquals(2, history.size());
        assertEquals("OPEN", history.get(0).getNewValue(), "the creation comes first");
        assertEquals("PENDING_RESPONSE", history.get(1).getNewValue());
        assertEquals(history, service.listHistory(ticket.getId(), 2), "the assignee sees the same history");
        assertThrows(BusinessException.class, () -> service.listHistory(ticket.getId(), 3));
    }

    private Ticket assigned(Ticket ticket, long employeeId) {
        ticket.setAssigneeId(employeeId);
        ticket.setStatus(TicketStatus.ASSIGNED);
        return work.forTickets().update(ticket);
    }

    private Ticket ticket(long authorId, TicketType type) {
        Ticket ticket = ticket(authorId);
        ticket.setType(type);
        return ticket;
    }

    private Ticket ticket(long authorId) {
        Ticket ticket = new Ticket();
        ticket.setFacilityId(facilityId);
        ticket.setType(TicketType.INSTALLATIONS);
        ticket.setDescription("The door of the gym does not close properly.");
        ticket.setAuthorId(authorId);
        return ticket;
    }

    private static Facility facility() {
        Facility facility = new Facility();
        facility.setName("Gym");
        facility.setWorkTeamId(1);
        return facility;
    }
}