package ips103.app.service.dashboard;

import java.time.LocalDate;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import ips103.app.domain.value.FacilityType;
import ips103.app.domain.value.Period;
import ips103.app.domain.value.TicketStatus;
import ips103.app.domain.value.TicketType;
import ips103.app.service.exceptions.BusinessException;

/**
 * Use cases of the club dashboard: the metrics that tell the administrator the
 * overall state of the club over some days.
 */
public interface ClubDashboardService {

    /**
     * Reads the metrics of the club over some days.
     *
     * @param from first day, included.
     * @param to   last day, included.
     * @return the metrics of those days.
     * @throws BusinessException if the session may not see them or the days are not a
     *                           valid range ({@code dashboard.range.order},
     *                           {@code dashboard.range.tooLong}).
     */
    ClubMetrics metrics(LocalDate from, LocalDate to) throws BusinessException;

    /**
     * The metrics of the club over some days.
     *
     * @param range        the days measured.
     * @param passes       the passes sold, day by day.
     * @param passesByType the passes sold for the facilities of each type, every type included.
     * @param members      how much the members used the club.
     * @param facilities   how much each facility was used.
     * @param tickets      the tickets opened, closed and still unresolved.
     */
    record ClubMetrics(Period range, PassSales passes, Map<FacilityType, PassSales> passesByType,
            MemberUsage members, List<FacilityUse> facilities, TicketStats tickets) {

        /** Keeps a copy of the sales by type and of the facilities. */
        public ClubMetrics {
            assert passesByType.keySet().containsAll(EnumSet.allOf(FacilityType.class)) : "every type is needed";
            Map<FacilityType, PassSales> byType = new EnumMap<>(FacilityType.class);
            byType.putAll(passesByType);
            passesByType = Collections.unmodifiableMap(byType);
            facilities = List.copyOf(facilities);
        }

        /**
         * The passes sold for the facilities of some types, day by day.
         *
         * @param types the types of facility.
         * @return their sales, every day of the range included.
         */
        public PassSales passesOf(Set<FacilityType> types) {
            assert types != null : "the types cannot be null";
            List<PassSales> chosen = types.stream().map(passesByType::get).toList();
            return new PassSales(IntStream.range(0, passes.perDay().size())
                    .mapToObj(index -> new DailySales(passes.perDay().get(index).day(),
                            chosen.stream().mapToInt(sales -> sales.perDay().get(index).sold()).sum(),
                            chosen.stream().mapToLong(sales -> sales.perDay().get(index).revenueCents()).sum()))
                    .toList());
        }

        /** @return the mean of the utilization rates of the facilities, 0 without facilities. */
        public double averageUtilization() {
            return facilities.stream().mapToDouble(FacilityUse::rate).average().orElse(0);
        }
    }

    /**
     * The passes sold over some days.
     *
     * @param perDay every day of the range, the ones without sales included.
     */
    record PassSales(List<DailySales> perDay) {

        /** Keeps a copy of the days. */
        public PassSales {
            perDay = List.copyOf(perDay);
        }

        /** @return how many passes were sold. */
        public int sold() {
            return perDay.stream().mapToInt(DailySales::sold).sum();
        }

        /** @return what the passes sold brought in, in euro cents. */
        public long revenueCents() {
            return perDay.stream().mapToLong(DailySales::revenueCents).sum();
        }
    }

    /**
     * The passes sold on one day.
     *
     * @param day          the day.
     * @param sold         how many passes were sold.
     * @param revenueCents what they brought in, in euro cents.
     */
    record DailySales(LocalDate day, int sold, long revenueCents) {
    }

    /**
     * How much the members used the club.
     *
     * @param usesSpent     uses spent by the attendees of the active bookings.
     * @param activeMembers members whose membership is in force.
     */
    record MemberUsage(int usesSpent, int activeMembers) {

        /** @return the uses spent per active member, 0 without members. */
        public double usesPerMember() {
            return activeMembers == 0 ? 0 : (double) usesSpent / activeMembers;
        }
    }

    /**
     * How much one facility was used.
     *
     * @param facilityId  id of the facility.
     * @param name        name of the facility, as stored.
     * @param type        what kind of facility it is.
     * @param bookedHours its working hours with at least one booking.
     * @param openHours   its working hours: the hours the club was open.
     */
    record FacilityUse(long facilityId, String name, FacilityType type, int bookedHours, int openHours) {

        /** Checks the facility. */
        public FacilityUse {
            assert name != null && type != null : "a facility has a name and a type";
        }

        /**
         * The utilization of the facility: the share of its working hours that were
         * booked, so 30 hours booked out of 60 is a half.
         *
         * @return the rate, from 0 to 1.
         */
        public double rate() {
            return openHours == 0 ? 0 : Math.min(1, (double) bookedHours / openHours);
        }
    }

    /**
     * The tickets of some days, and the ones unresolved now.
     *
     * @param openedByType       tickets opened in the range, by type, every type included.
     * @param closed             tickets closed in the range.
     * @param unresolvedByStatus tickets not closed now, by state, every such state included.
     * @param unresolvedAtEnd    tickets waiting to be resolved when the range ended, or
     *                           now if it has not ended yet.
     */
    record TicketStats(Map<TicketType, Integer> openedByType, int closed,
            Map<TicketStatus, Integer> unresolvedByStatus, int unresolvedAtEnd) {

        /** Keeps a copy of the counts, in the order of their enums. */
        public TicketStats {
            openedByType = Collections.unmodifiableMap(new EnumMap<>(openedByType));
            unresolvedByStatus = Collections.unmodifiableMap(new EnumMap<>(unresolvedByStatus));
        }

        /** @return how many tickets were opened in the range. */
        public int opened() {
            return openedByType.values().stream().mapToInt(Integer::intValue).sum();
        }

        /** @return how many tickets are not closed now. */
        public int unresolved() {
            return unresolvedByStatus.values().stream().mapToInt(Integer::intValue).sum();
        }
    }
}
