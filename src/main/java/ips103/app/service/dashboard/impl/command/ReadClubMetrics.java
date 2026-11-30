package ips103.app.service.dashboard.impl.command;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import ips103.app.domain.entity.Booking;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.Pass;
import ips103.app.domain.value.FacilityType;
import ips103.app.domain.value.Period;
import ips103.app.persistence.Tickets;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.dashboard.ClubDashboardService.ClubMetrics;
import ips103.app.service.dashboard.ClubDashboardService.TicketStats;
import ips103.app.service.dashboard.impl.command.utils.SalesReport;
import ips103.app.service.dashboard.impl.command.utils.TicketReport;
import ips103.app.service.dashboard.impl.command.utils.UseReport;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that reads what the metrics of the club need over some days and leaves
 * the measuring to the reports.
 */
@RequiresPermission(Permission.VIEW_CLUB_DASHBOARD)
public final class ReadClubMetrics implements Command<ClubMetrics> {
    /** Longest range measured, in days: a year, a leap one included. */
    public static final int MAXIMUM_DAYS = 366;

    private final LocalDate from;
    private final LocalDate to;
    private final LocalDateTime now;

    /**
     * Creates the command.
     *
     * @param from first day, included.
     * @param to   last day, included.
     * @param now  the moment it is read, after which nothing has happened yet.
     */
    public ReadClubMetrics(LocalDate from, LocalDate to, LocalDateTime now) {
        assert from != null && to != null && now != null : "the days and the moment cannot be null";
        this.from = from;
        this.to = to;
        this.now = now;
    }

    /**
     * Reads the metrics of the days.
     *
     * @param work operations available during the command.
     * @return the metrics.
     * @throws BusinessException if the days are not a valid range.
     */
    @Override
    public ClubMetrics execute(UnitOfWork work) throws BusinessException {
        requireAValidRange();
        Period range = new Period(from, to);
        Map<Facility, List<Booking>> bookings = bookingsByFacility(work);
        List<Pass> sold = work.forPasses().findPurchasedBetween(from, to);
        Map<Long, FacilityType> types = bookings.keySet().stream()
                .collect(Collectors.toMap(Facility::getId, Facility::getType));
        return new ClubMetrics(range, SalesReport.of(sold, range), SalesReport.byType(sold, types, range),
                UseReport.ofMembers(bookings.values().stream().flatMap(List::stream).toList(),
                        work.forMembers().findAll()),
                bookings.entrySet().stream()
                        .map(facility -> UseReport.ofFacility(facility.getKey(), facility.getValue(), range))
                        .toList(),
                ticketsOf(work.forTickets()));
    }

    /** The last day cannot come before the first, and a range covers a year at most. */
    private void requireAValidRange() throws BusinessException {
        BusinessChecks.check(!to.isBefore(from), "to", "dashboard.range.order");
        BusinessChecks.check(ChronoUnit.DAYS.between(from, to) < MAXIMUM_DAYS, "to", "dashboard.range.tooLong");
    }

    /** The active bookings of each facility that start within the days, facilities in their order. */
    private Map<Facility, List<Booking>> bookingsByFacility(UnitOfWork work) {
        Map<Facility, List<Booking>> bookings = new LinkedHashMap<>();
        for (Facility facility : work.forFacilities().findAll())
            bookings.put(facility, bookingsOf(work, facility));
        return bookings;
    }

    private List<Booking> bookingsOf(UnitOfWork work, Facility facility) {
        return work.forBookings().findActiveOfFacilityBetween(facility.getId(), from.atStartOfDay(),
                to.plusDays(1).atStartOfDay());
    }

    /** The tickets of the days, and the ones waiting when the days ended, or now if they have not. */
    private TicketStats ticketsOf(Tickets tickets) {
        LocalDateTime end = to.plusDays(1).atStartOfDay();
        return TicketReport.of(tickets.findOpenedBetween(from, to), tickets.countClosedBetween(from, to),
                tickets.findUnclosed(), tickets.countUnresolvedAt(end.isAfter(now) ? now : end));
    }
}
