package ips103.app.service.ticket.impl.command;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Ticket;
import ips103.app.domain.entity.TicketComment;
import ips103.app.domain.entity.TicketHistoryEntry;
import ips103.app.domain.validation.ValidationResult;
import ips103.app.domain.value.TicketCommentType;
import ips103.app.domain.value.TicketStatus;
import ips103.app.persistence.Employees;
import ips103.app.persistence.Facilities;
import ips103.app.persistence.Tickets;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that opens a ticket, merging it with an already open one of the
 * same facility, type and day if there is one.
 */
@RequiresPermission(Permission.OPEN_TICKET)
public class OpenTicket implements Command<Ticket>, RequiresSelf {
    private final Ticket ticket;
    private final Clock clock;
    private final String report;

    /**
     * Creates the command.
     *
     * @param ticket ticket to open, with its facility, type, description and
     *               author already set.
     * @param clock  clock that gives the current date and time.
     */
    public OpenTicket(Ticket ticket, Clock clock) {
        this(ticket, clock, null);
    }

    /**
     * Opens an automatic ticket with a full report stored in its comments.
     * Every supplied report is retained, even if this employee reported before.
     * Ordinary manually opened tickets keep their existing merge behavior.
     */
    public OpenTicket(Ticket ticket, Clock clock, String report) {
        assert ticket != null : "ticket cannot be null";
        assert ticket.getAuthorId() > 0 : "authorId must be positive: " + ticket.getAuthorId();

        this.ticket = ticket;
        this.clock = clock;
        if (report != null && report.isBlank())
            throw new IllegalArgumentException("The automatic report cannot be blank");
        this.report = report;
    }

    /**
     * Validates the ticket, checks its facility exists, and either merges it
     * with an already open one or creates it.
     *
     * @param work operations available during the command.
     * @return the opened ticket, or the existing one it was merged into.
     * @throws BusinessException if the ticket breaks a domain rule or its
     *                           facility does not exist.
     */
    @Override
    public Ticket execute(UnitOfWork work) throws BusinessException {
        LocalDate today = LocalDate.now(clock);
        ticket.setStatus(TicketStatus.OPEN);
        ticket.setOpenedOn(today);
        ticket.setCreatedAt(LocalDateTime.now(clock));
        ticket.setUpdatedAt(ticket.getCreatedAt());

        ValidationResult validation = ticket.validate();
        BusinessChecks.check(validation);

        Facilities facilities = work.forFacilities();
        BusinessChecks.requirePresent(facilities.findById(ticket.getFacilityId()),
                "Facility " + ticket.getFacilityId() + " does not exist");

        Tickets tickets = work.forTickets();
        Optional<Ticket> duplicate = tickets.findOpenDuplicate(ticket.getFacilityId(), ticket.getType(), today);
        if (duplicate.isPresent())
            return merge(tickets, duplicate.get());
        Ticket created = create(work.forEmployees(), tickets);
        if (report != null)
            tickets.addComment(new TicketComment(0, created.getId(), ticket.getAuthorId(),
                    TicketCommentType.COMMENT, report, LocalDateTime.now(clock)));
        return created;
    }

    /** Adds the author as a new reporter of an already open ticket. */
    private Ticket merge(Tickets tickets, Ticket existing) {
        boolean alreadyReported = existing.getAuthorId() == ticket.getAuthorId()
                || tickets.isReporter(existing.getId(), ticket.getAuthorId());
        if (!alreadyReported)
            tickets.addReporter(existing.getId(), ticket.getAuthorId());
        if (!alreadyReported || report != null) {
            TicketComment comment = new TicketComment(0, existing.getId(), ticket.getAuthorId(),
                    TicketCommentType.MERGED_REPORT, report != null ? report : ticket.getDescription(),
                    LocalDateTime.now(clock));
            tickets.addComment(comment);
        }
        if (report != null) {
            existing.setUpdatedAt(LocalDateTime.now(clock));
            tickets.update(existing);
        }
        return existing;
    }

    /**
     * Saves the new ticket, assigns it if someone is on duty and records it in the
     * audit trail.
     */
    private Ticket create(Employees employees, Tickets tickets) {
        LocalDateTime now = LocalDateTime.now(clock);
        Optional<Long> assignee = chooseAssignee(employees, tickets, now);
        if (assignee.isPresent()) {
            ticket.setAssigneeId(assignee.get());
            ticket.setStatus(TicketStatus.ASSIGNED);
        }
        tickets.save(ticket);
        tickets.addHistoryEntry(new TicketHistoryEntry(0, ticket.getId(), ticket.getAuthorId(), "status", null,
                TicketStatus.OPEN.name(), now));
        if (assignee.isPresent()) {
            tickets.addHistoryEntry(new TicketHistoryEntry(0, ticket.getId(), null, "assignee", null,
                    assignee.get().toString(), now));
            tickets.addHistoryEntry(new TicketHistoryEntry(0, ticket.getId(), null, "status",
                    TicketStatus.OPEN.name(), TicketStatus.ASSIGNED.name(), now));
        }
        return ticket;
    }

    /**
     * Chooses who takes the new ticket: of the team members scheduled to work
     * in the next 72 hours, the one with the fewest unclosed tickets. They come
     * ordered by id, so with a tie the lowest id wins.
     *
     * @return the id of the chosen employee, or {@code Optional.empty()} if
     *         nobody of the team is scheduled to work.
     */
    private Optional<Long> chooseAssignee(Employees employees, Tickets tickets,
            LocalDateTime now) {
        List<Employee> onDuty = employees.findOnDutyForFacility(ticket.getFacilityId(), now);
        Long chosen = null;
        int fewest = Integer.MAX_VALUE;
        for (Employee employee : onDuty) {
            int unclosed = tickets.countUnclosedAssignedTo(employee.getId());
            if (unclosed < fewest) {
                chosen = employee.getId();
                fewest = unclosed;
            }
        }
        return Optional.ofNullable(chosen);
    }

    /** {@inheritDoc} */
    @Override
    public Owner owner() {
        return Owner.fromEmployeeId(ticket.getAuthorId());
    }
}
