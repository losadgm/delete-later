package ips103.app.persistence.memory;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import ips103.app.domain.entity.Ticket;
import ips103.app.domain.entity.TicketComment;
import ips103.app.domain.entity.TicketHistoryEntry;
import ips103.app.domain.value.TicketStatus;
import ips103.app.domain.value.TicketType;
import ips103.app.persistence.Tickets;
import ips103.app.service.exceptions.UnexpectedException;

/**
 * In-memory implementation of the {@link Tickets} port, for running the
 * application without a database.
 */
public final class InMemoryTickets implements Tickets {
    private static final int INITIAL_VERSION = 1;

    private final Map<Long, Ticket> byId = new LinkedHashMap<>();
    private final Map<Long, Set<Long>> reportersByTicket = new LinkedHashMap<>();
    private final Map<Long, TicketComment> commentsById = new LinkedHashMap<>();
    private final Map<Long, TicketHistoryEntry> historyById = new LinkedHashMap<>();
    private long nextTicketId = 1;
    private long nextCommentId = 1;
    private long nextHistoryId = 1;

    /** {@inheritDoc} */
    @Override
    public Ticket save(Ticket ticket) {
        ticket.setId(nextTicketId++);
        ticket.setVersion(INITIAL_VERSION);
        byId.put(ticket.getId(), copyOf(ticket));
        reportersByTicket.put(ticket.getId(), new LinkedHashSet<>());
        return ticket;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Ticket> findById(long id) {
        return Optional.ofNullable(byId.get(id)).map(InMemoryTickets::copyOf);
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Ticket> findOpenDuplicate(long facilityId, TicketType type, LocalDate openedOn) {
        return byId.values().stream()
                .filter(ticket -> ticket.getFacilityId() == facilityId)
                .filter(ticket -> ticket.getType() == type)
                .filter(ticket -> ticket.getOpenedOn().equals(openedOn))
                .filter(ticket -> ticket.getStatus() != TicketStatus.CLOSED)
                .map(InMemoryTickets::copyOf)
                .findFirst();
    }

    /** {@inheritDoc} */
    @Override
    public void addReporter(long ticketId, long employeeId) {
        reportersByTicket.computeIfAbsent(ticketId, id -> new LinkedHashSet<>()).add(employeeId);
    }

    /** {@inheritDoc} */
    @Override
    public boolean isReporter(long ticketId, long employeeId) {
        return reportersByTicket.getOrDefault(ticketId, Set.of()).contains(employeeId);
    }

    /** {@inheritDoc} */
    @Override
    public TicketComment addComment(TicketComment comment) {
        comment.setId(nextCommentId++);
        commentsById.put(comment.getId(), copyOf(comment));
        return comment;
    }

    /** {@inheritDoc} */
    @Override
    public TicketHistoryEntry addHistoryEntry(TicketHistoryEntry entry) {
        entry.setId(nextHistoryId++);
        historyById.put(entry.getId(), copyOf(entry));
        return entry;
    }

    /** Number of stored tickets. */
    public int count() {
        return byId.size();
    }

    /** Number of reporters stored for a ticket (for tests). */
    public int reporterCount(long ticketId) {
        return reportersByTicket.getOrDefault(ticketId, Set.of()).size();
    }

    /** Number of comments stored for a ticket (for tests). */
    public long commentCount(long ticketId) {
        return commentsById.values().stream().filter(comment -> comment.getTicketId() == ticketId).count();
    }

    /** Number of history entries stored for a ticket (for tests). */
    public long historyCount(long ticketId) {
        return historyById.values().stream().filter(entry -> entry.getTicketId() == ticketId).count();
    }

    Snapshot snapshot() {
        Map<Long, Set<Long>> reporters = new LinkedHashMap<>();
        reportersByTicket.forEach((id, set) -> reporters.put(id, new LinkedHashSet<>(set)));
        return new Snapshot(new LinkedHashMap<>(byId), reporters, new LinkedHashMap<>(commentsById),
                new LinkedHashMap<>(historyById));
    }

    void restore(Snapshot snapshot) {
        byId.clear();
        byId.putAll(snapshot.tickets());
        reportersByTicket.clear();
        reportersByTicket.putAll(snapshot.reporters());
        commentsById.clear();
        commentsById.putAll(snapshot.comments());
        historyById.clear();
        historyById.putAll(snapshot.history());
    }

    private static Ticket copyOf(Ticket ticket) {
        return new Ticket(ticket.getId(), ticket.getVersion(), ticket.getFacilityId(), ticket.getType(),
                ticket.getDescription(), ticket.getStatus(), ticket.getAuthorId(), ticket.getAssigneeId(),
                ticket.getOpenedOn(), ticket.getCreatedAt(), ticket.getUpdatedAt());
    }

    private static TicketComment copyOf(TicketComment comment) {
        return new TicketComment(comment.getId(), comment.getTicketId(), comment.getAuthorId(), comment.getKind(),
                comment.getText(), comment.getCreatedAt());
    }

    private static TicketHistoryEntry copyOf(TicketHistoryEntry entry) {
        return new TicketHistoryEntry(entry.getId(), entry.getTicketId(), entry.getChangedById(), entry.getField(),
                entry.getOldValue(), entry.getNewValue(), entry.getChangedAt());
    }

    /** Copy of the in-memory data, to restore it when a transaction fails. */
    record Snapshot(Map<Long, Ticket> tickets, Map<Long, Set<Long>> reporters, Map<Long, TicketComment> comments,
            Map<Long, TicketHistoryEntry> history) {
    }

    /** {@inheritDoc} */
    @Override
    public int countUnclosedAssignedTo(long employeeId) {
        return (int) byId.values().stream()
                .filter(ticket -> ticket.getAssigneeId() != null && ticket.getAssigneeId() == employeeId)
                .filter(ticket -> ticket.getStatus() != TicketStatus.CLOSED)
                .count();
    }

    /** {@inheritDoc} */
    @Override
    public List<Ticket> findOpenedBetween(LocalDate from, LocalDate to) {
        return byId.values().stream()
                .filter(ticket -> !ticket.getOpenedOn().isBefore(from) && !ticket.getOpenedOn().isAfter(to))
                .sorted(Comparator.comparing(Ticket::getOpenedOn).thenComparing(Ticket::getCreatedAt)
                        .thenComparingLong(Ticket::getId))
                .map(InMemoryTickets::copyOf)
                .toList();
    }

    /** {@inheritDoc} */
    @Override
    public int countClosedBetween(LocalDate from, LocalDate to) {
        return (int) historyById.values().stream()
                .filter(entry -> "status".equals(entry.getField())
                        && TicketStatus.CLOSED.name().equals(entry.getNewValue())
                        && !entry.getChangedAt().toLocalDate().isBefore(from)
                        && !entry.getChangedAt().toLocalDate().isAfter(to))
                .map(TicketHistoryEntry::getTicketId).distinct().count();
    }

    /** {@inheritDoc} */
    @Override
    public int countUnresolvedAt(LocalDateTime at) {
        return (int) byId.values().stream()
                .filter(ticket -> ticket.getCreatedAt().isBefore(at))
                .filter(ticket -> ticket.getStatus() != TicketStatus.CLOSED || !closedAt(ticket).isBefore(at))
                .count();
    }

    /** When a ticket was closed: by its history, or when it was last updated without one. */
    private LocalDateTime closedAt(Ticket ticket) {
        return historyById.values().stream()
                .filter(entry -> entry.getTicketId() == ticket.getId() && "status".equals(entry.getField())
                        && TicketStatus.CLOSED.name().equals(entry.getNewValue()))
                .map(TicketHistoryEntry::getChangedAt).max(LocalDateTime::compareTo).orElse(ticket.getUpdatedAt());
    }

    /** {@inheritDoc} */
    @Override
    public List<Ticket> findUnclosed() {
        return byId.values().stream()
                .filter(ticket -> ticket.getStatus() != TicketStatus.CLOSED)
                .sorted(Comparator.comparingLong(Ticket::getFacilityId).thenComparing(Ticket::getCreatedAt)
                        .thenComparingLong(Ticket::getId))
                .map(InMemoryTickets::copyOf)
                .toList();
    }

    /** {@inheritDoc} */
    @Override
    public List<Ticket> findLatestUnclosed(int limit) {
        return byId.values().stream()
                .filter(ticket -> ticket.getStatus() != TicketStatus.CLOSED)
                .sorted(Comparator.comparing(Ticket::getCreatedAt).thenComparing(Ticket::getId).reversed())
                .limit(limit)
                .map(InMemoryTickets::copyOf)
                .toList();
    }

    /** {@inheritDoc} */
    @Override
    public List<Ticket> findByAssignee(long employeeId) {
        return byId.values().stream()
                .filter(ticket -> ticket.getAssigneeId() != null && ticket.getAssigneeId() == employeeId)
                .sorted(Comparator.comparing(Ticket::getCreatedAt).thenComparing(Ticket::getId).reversed())
                .map(InMemoryTickets::copyOf)
                .toList();
    }

    /** {@inheritDoc} */
    @Override
    public Ticket update(Ticket ticket) {
        Ticket stored = byId.get(ticket.getId());
        if (stored == null || stored.getVersion() != ticket.getVersion())
            throw new UnexpectedException("Ticket " + ticket.getId() + " changed since it was read");
        ticket.setVersion(stored.getVersion() + 1);
        byId.put(ticket.getId(), copyOf(ticket));
        return ticket;
    }

    /** {@inheritDoc} */
    @Override
    public List<Ticket> findByAuthorOrReporter(long employeeId) {
        return byId.values().stream()
                .filter(ticket -> ticket.getAuthorId() == employeeId || isReporter(ticket.getId(), employeeId))
                .sorted(Comparator.comparing(Ticket::getCreatedAt).thenComparing(Ticket::getId).reversed())
                .map(InMemoryTickets::copyOf)
                .toList();
    }

    /** {@inheritDoc} */
    @Override
    public List<TicketComment> findComments(long ticketId) {
        return commentsById.values().stream()
                .filter(comment -> comment.getTicketId() == ticketId)
                .sorted(Comparator.comparing(TicketComment::getCreatedAt).thenComparing(TicketComment::getId))
                .map(InMemoryTickets::copyOf)
                .toList();
    }

    /** {@inheritDoc} */
    @Override
    public List<TicketHistoryEntry> findHistory(long ticketId) {
        return historyById.values().stream()
                .filter(entry -> entry.getTicketId() == ticketId)
                .sorted(Comparator.comparing(TicketHistoryEntry::getChangedAt).thenComparing(TicketHistoryEntry::getId))
                .map(InMemoryTickets::copyOf)
                .toList();
    }

    /** {@inheritDoc} */
    @Override
    public List<TicketComment> findCommentsBy(long employeeId) {
        return commentsById.values().stream().filter(comment -> comment.getAuthorId() == employeeId)
                .sorted(Comparator.comparing(TicketComment::getCreatedAt).thenComparing(TicketComment::getId)
                        .reversed())
                .map(InMemoryTickets::copyOf).toList();
    }

    /** {@inheritDoc} */
    @Override
    public List<TicketHistoryEntry> findHistoryBy(long employeeId) {
        return historyById.values().stream()
                .filter(entry -> entry.getChangedById() != null && entry.getChangedById() == employeeId)
                .sorted(Comparator.comparing(TicketHistoryEntry::getChangedAt).thenComparing(TicketHistoryEntry::getId)
                        .reversed())
                .map(InMemoryTickets::copyOf).toList();
    }
}