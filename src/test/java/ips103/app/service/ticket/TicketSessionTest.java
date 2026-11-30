package ips103.app.service.ticket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.Ticket;
import ips103.app.domain.entity.User.Role;
import ips103.app.domain.entity.User;
import ips103.app.domain.value.TicketType;
import ips103.app.persistence.memory.InMemoryCommandExecutor;
import ips103.app.persistence.memory.InMemoryUnitOfWork;
import ips103.app.service.auth.session.Principal;
import ips103.app.service.exceptions.AccessDeniedException;

/**
 * Tests of the ticket use cases through the guard: who may run them and in
 * whose name.
 */
class TicketSessionTest {
    private static final long EMPLOYEE = 7;

    private InMemoryUnitOfWork work;
    private CompositionRoot root;
    private long facilityId;

    @BeforeEach
    void setUp() {
        work = new InMemoryUnitOfWork();
        root = new CompositionRoot(new InMemoryCommandExecutor(work));
        Facility facility = new Facility();
        facility.setName("Gym");
        facility.setWorkTeamId(1);
        facilityId = work.forFacilities().add(facility).getId();
    }

    @Test
    void rejectsEveryTicketUseCaseWithoutASession() {
        assertThrows(AccessDeniedException.class, () -> root.tickets.listFacilities());
        assertThrows(AccessDeniedException.class, () -> root.tickets.openTicket(ticket(EMPLOYEE)));
        assertThrows(AccessDeniedException.class, () -> root.tickets.listMyTickets(EMPLOYEE));
        assertThrows(AccessDeniedException.class, () -> root.tickets.listAssignedTickets(EMPLOYEE));
        assertEquals(0, work.forTickets().count());
    }

    @Test
    void letsAnOperatorWorkWithTheirOwnTickets() throws Exception {
        root.session.login(Principal.fromEmployee(new User(1, 1, 0, "operator", Role.OPERATOR), EMPLOYEE));

        Ticket opened = root.tickets.openTicket(ticket(EMPLOYEE));

        assertEquals(1, root.tickets.listFacilities().size());
        assertEquals(opened.getId(), root.tickets.listMyTickets(EMPLOYEE).get(0).getId());
        assertTrue(root.tickets.listAssignedTickets(EMPLOYEE).isEmpty());
        assertEquals(1, root.tickets.listHistory(opened.getId(), EMPLOYEE).size());
    }

    @Test
    void rejectsWorkingWithTheTicketsOfAnotherEmployee() throws Exception {
        root.session.login(Principal.fromEmployee(new User(1, 1, 0, "operator", Role.OPERATOR), EMPLOYEE));
        long other = EMPLOYEE + 1;

        assertThrows(AccessDeniedException.class, () -> root.tickets.openTicket(ticket(other)));
        assertThrows(AccessDeniedException.class, () -> root.tickets.listMyTickets(other));
        assertThrows(AccessDeniedException.class, () -> root.tickets.listAssignedTickets(other));
        assertThrows(AccessDeniedException.class, () -> root.tickets.listComments(1, other));
        assertThrows(AccessDeniedException.class, () -> root.tickets.addComment(1, other, "text"));
        assertThrows(AccessDeniedException.class, () -> root.tickets.closeTicket(1, other, "done"));
        assertEquals(0, work.forTickets().count());
    }

    @Test
    void deniesATicketToAnEmployeeWhoHasNothingToDoWithIt() throws Exception {
        long other = EMPLOYEE + 1;
        root.session.login(Principal.fromEmployee(new User(2, 1, 0, "other", Role.OPERATOR), other));
        long ticketId = root.tickets.openTicket(ticket(other)).getId();
        root.session.login(Principal.fromEmployee(new User(1, 1, 0, "operator", Role.OPERATOR), EMPLOYEE));

        assertEquals(AccessDeniedException.Reason.NOT_INVOLVED, assertThrows(AccessDeniedException.class,
                () -> root.tickets.listComments(ticketId, EMPLOYEE)).reason());
        assertThrows(AccessDeniedException.class, () -> root.tickets.listHistory(ticketId, EMPLOYEE));
        assertThrows(AccessDeniedException.class, () -> root.tickets.addComment(ticketId, EMPLOYEE, "text"));
        assertThrows(AccessDeniedException.class, () -> root.tickets.requestDetails(ticketId, EMPLOYEE, "why"));
        assertThrows(AccessDeniedException.class, () -> root.tickets.closeTicket(ticketId, EMPLOYEE, "done"));
        assertEquals(0, work.forTickets().commentCount(ticketId), "nothing was written");
    }

    @Test
    void rejectsTheTicketsOfAMemberWhoIsNotAnOperator() {
        root.session.login(Principal.fromMember(new User(1, 1, 0, "member", Role.MEMBER), EMPLOYEE));

        assertThrows(AccessDeniedException.class, () -> root.tickets.listFacilities());
        assertThrows(AccessDeniedException.class, () -> root.tickets.openTicket(ticket(EMPLOYEE)));
    }

    private Ticket ticket(long authorId) {
        Ticket ticket = new Ticket();
        ticket.setFacilityId(facilityId);
        ticket.setType(TicketType.INSTALLATIONS);
        ticket.setDescription("The door of the gym does not close properly.");
        ticket.setAuthorId(authorId);
        return ticket;
    }
}
