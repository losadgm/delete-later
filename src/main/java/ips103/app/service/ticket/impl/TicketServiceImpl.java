package ips103.app.service.ticket.impl;

import java.time.Clock;
import java.util.List;

import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.Ticket;
import ips103.app.domain.entity.TicketComment;
import ips103.app.domain.entity.TicketHistoryEntry;
import ips103.app.domain.value.TicketStatus;
import ips103.app.service.CommandExecutor;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.ticket.TicketService;
import ips103.app.service.ticket.impl.command.AddTicketComment;
import ips103.app.service.ticket.impl.command.ChangeTicketStatus;
import ips103.app.service.ticket.impl.command.CloseTicket;
import ips103.app.service.ticket.impl.command.ListAssignedTickets;
import ips103.app.service.ticket.impl.command.ListFacilities;
import ips103.app.service.ticket.impl.command.ListLatestTickets;
import ips103.app.service.ticket.impl.command.ListMyTickets;
import ips103.app.service.ticket.impl.command.ListTicketComments;
import ips103.app.service.ticket.impl.command.ListTicketCommentsForAdmin;
import ips103.app.service.ticket.impl.command.ListTicketHistory;
import ips103.app.service.ticket.impl.command.ListTicketHistoryForAdmin;
import ips103.app.service.ticket.impl.command.OpenTicket;
import ips103.app.service.ticket.impl.command.ReassignTicket;
import ips103.app.service.ticket.impl.command.RequestTicketDetails;


/**
 * Service that opens tickets.
 */
public class TicketServiceImpl implements TicketService {

    private final CommandExecutor cx;
    private final Clock clock;

    /**
     * Creates the service.
     *
     * @param cx executor that runs the commands.
     * @param clock clock that gives the current date and time.
     */
    public TicketServiceImpl(CommandExecutor cx, Clock clock) {
        this.cx = cx;
        this.clock = clock;
    }

    /** {@inheritDoc} */
    @Override
    public Ticket openTicket(Ticket ticket) throws BusinessException {
        return cx.execute(new OpenTicket(ticket, clock));
    }

    /** {@inheritDoc} */
    @Override
    public List<Facility> listFacilities() throws BusinessException {
        return cx.execute(new ListFacilities());
    }

        /** {@inheritDoc} */
    @Override
    public List<Ticket> listAssignedTickets(long employeeId) throws BusinessException {
        return cx.execute(new ListAssignedTickets(employeeId));
    }

        /** {@inheritDoc} */
    @Override
    public Ticket requestDetails(long ticketId, long employeeId, String message) throws BusinessException {
        return cx.execute(new RequestTicketDetails(ticketId, employeeId, message, clock));
    }

        /** {@inheritDoc} */
    @Override
    public Ticket closeTicket(long ticketId, long employeeId, String resolution) throws BusinessException {
        return cx.execute(new CloseTicket(ticketId, employeeId, resolution, clock));
    }

        /** {@inheritDoc} */
    @Override
    public List<Ticket> listMyTickets(long employeeId) throws BusinessException {
        return cx.execute(new ListMyTickets(employeeId));
    }

    /** {@inheritDoc} */
    @Override
    public List<TicketComment> listComments(long ticketId, long employeeId) throws BusinessException {
        return cx.execute(new ListTicketComments(ticketId, employeeId));
    }

    /** {@inheritDoc} */
    @Override
    public Ticket addComment(long ticketId, long employeeId, String text) throws BusinessException {
        return cx.execute(new AddTicketComment(ticketId, employeeId, text, clock));
    }

    /** {@inheritDoc} */
    @Override
    public List<TicketHistoryEntry> listHistory(long ticketId, long employeeId) throws BusinessException {
        return cx.execute(new ListTicketHistory(ticketId, employeeId));
    }

    /** {@inheritDoc} */
    @Override
    public List<Ticket> listLatestTickets(int howMany) throws BusinessException {
        return cx.execute(new ListLatestTickets(howMany));
    }

    /** {@inheritDoc} */
    @Override
    public Ticket reassignTicket(long ticketId, long assigneeId, long adminId) throws BusinessException {
        return cx.execute(new ReassignTicket(ticketId, assigneeId, adminId, clock));
    }

    /** {@inheritDoc} */
    @Override
    public List<TicketComment> listCommentsForAdmin(long ticketId) throws BusinessException {
        return cx.execute(new ListTicketCommentsForAdmin(ticketId));
    }

    /** {@inheritDoc} */
    @Override
    public List<TicketHistoryEntry> listHistoryForAdmin(long ticketId) throws BusinessException {
        return cx.execute(new ListTicketHistoryForAdmin(ticketId));
    }

    /** {@inheritDoc} */
    @Override
    public Ticket changeTicketStatus(long ticketId, TicketStatus status, long adminId) throws BusinessException {
        return cx.execute(new ChangeTicketStatus(ticketId, status, adminId, clock));
    }
}