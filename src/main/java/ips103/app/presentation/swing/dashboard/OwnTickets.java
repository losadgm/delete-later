package ips103.app.presentation.swing.dashboard;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Ticket;
import ips103.app.presentation.swing.facilitymap.TicketInvolvement;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;

/**
 * The tickets the employee signed in takes part in: those they opened or reported,
 * and those assigned to them. Only these open from the dashboard.
 */
final class OwnTickets {
    private final Map<Long, Ticket> reported;
    private final Map<Long, Ticket> assigned;

    private OwnTickets(List<Ticket> reported, List<Ticket> assigned) {
        this.reported = byId(reported);
        this.assigned = byId(assigned);
    }

    /** @return no ticket, for a session that takes part in none. */
    static OwnTickets none() {
        return new OwnTickets(List.of(), List.of());
    }

    /**
     * Reads the tickets of the employee signed in.
     *
     * @param root composition root of the application.
     * @return their tickets, none when the session is not an employee who sees tickets.
     * @throws BusinessException if the tickets cannot be read.
     */
    static OwnTickets of(CompositionRoot root) throws BusinessException {
        Optional<Long> employee = root.session.employeeId();
        if (employee.isEmpty() || !root.authorization.has(Permission.VIEW_OWN_TICKETS))
            return none();
        return new OwnTickets(root.tickets.listMyTickets(employee.get()),
                root.tickets.listAssignedTickets(employee.get()));
    }

    /**
     * @param ticketId id of a ticket.
     * @return the ticket, when the employee takes part in it.
     */
    Optional<Ticket> find(long ticketId) {
        return Optional.ofNullable(reported.getOrDefault(ticketId, assigned.get(ticketId)));
    }

    /**
     * @param ticketId id of a ticket.
     * @return the part the employee takes in it, empty when none.
     */
    Set<TicketInvolvement> involvementIn(long ticketId) {
        Set<TicketInvolvement> parts = EnumSet.noneOf(TicketInvolvement.class);
        if (reported.containsKey(ticketId))
            parts.add(TicketInvolvement.OPENED);
        if (assigned.containsKey(ticketId))
            parts.add(TicketInvolvement.ASSIGNED);
        return parts;
    }

    /**
     * @param ticketId id of a ticket.
     * @return whether the employee opened or reported it.
     */
    boolean reported(long ticketId) {
        return reported.containsKey(ticketId);
    }

    private static Map<Long, Ticket> byId(List<Ticket> tickets) {
        return tickets.stream().collect(Collectors.toUnmodifiableMap(Ticket::getId, Function.identity(),
                (first, same) -> first));
    }
}
