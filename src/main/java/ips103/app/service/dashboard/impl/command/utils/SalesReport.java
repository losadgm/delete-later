package ips103.app.service.dashboard.impl.command.utils;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import ips103.app.domain.entity.Pass;
import ips103.app.domain.value.FacilityType;
import ips103.app.domain.value.PassBundle;
import ips103.app.domain.value.Period;
import ips103.app.service.dashboard.ClubDashboardService.DailySales;
import ips103.app.service.dashboard.ClubDashboardService.PassSales;

/** Measures the passes sold over some days, day by day. */
public final class SalesReport {

    private SalesReport() {
    }

    /**
     * Adds up the passes bought on each day of a range.
     *
     * @param passes the passes bought within the range.
     * @param range  the days measured.
     * @return the sales of every day of the range, the ones without sales at zero.
     */
    public static PassSales of(List<Pass> passes, Period range) {
        assert passes != null && range != null : "the passes and the range are needed";
        Map<LocalDate, List<Pass>> byDay = passes.stream().collect(Collectors.groupingBy(Pass::getPurchasedOn));
        return new PassSales(range.start().datesUntil(range.end().plusDays(1))
                .map(day -> salesOf(day, byDay.getOrDefault(day, List.of()))).toList());
    }

    /**
     * Adds up the passes bought on each day of a range for the facilities of each
     * type. A pass of a facility that is not given counts for no type.
     *
     * @param passes the passes bought within the range.
     * @param types  the type of each facility, by its id.
     * @param range  the days measured.
     * @return the sales of every type, every type and every day included.
     */
    public static Map<FacilityType, PassSales> byType(List<Pass> passes, Map<Long, FacilityType> types,
            Period range) {
        assert passes != null && types != null && range != null : "the passes, the types and the range are needed";
        Map<FacilityType, PassSales> sales = new EnumMap<>(FacilityType.class);
        for (FacilityType type : FacilityType.values())
            sales.put(type, of(passes.stream().filter(pass -> types.get(pass.getFacilityId()) == type).toList(),
                    range));
        return sales;
    }

    private static DailySales salesOf(LocalDate day, List<Pass> passes) {
        return new DailySales(day, passes.size(), passes.stream().mapToLong(SalesReport::priceOf).sum());
    }

    /** What a pass brought in: what was paid, or the price of its bundle when that was not kept. */
    private static long priceOf(Pass pass) {
        return pass.getPaidCents() != null ? pass.getPaidCents()
                : PassBundle.forUses(pass.getUsesBought()).priceCents();
    }
}
