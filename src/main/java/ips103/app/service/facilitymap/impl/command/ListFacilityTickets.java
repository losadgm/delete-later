package ips103.app.service.facilitymap.impl.command;

import java.util.List;

import ips103.app.domain.entity.Ticket;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.facilitymap.FacilityMapService.FacilityTicket;

/**
 * Command that lists the unresolved tickets of every facility, with their basic
 * details only: who reported or handles them stays in the ticket.
 */
@RequiresPermission(Permission.VIEW_FACILITY_TICKETS)
public final class ListFacilityTickets implements Command<List<FacilityTicket>> {

    /**
     * Reads the tickets that are not closed.
     *
     * @param work operations available during the command.
     * @return the tickets, by facility and oldest first.
     */
    @Override
    public List<FacilityTicket> execute(UnitOfWork work) {
        return work.forTickets().findUnclosed().stream().map(ListFacilityTickets::ticketOf).toList();
    }

    private static FacilityTicket ticketOf(Ticket ticket) {
        return new FacilityTicket(ticket.getId(), ticket.getFacilityId(), ticket.getType(), ticket.getStatus(),
                ticket.getOpenedOn(), ticket.getDescription().strip());
    }
}
