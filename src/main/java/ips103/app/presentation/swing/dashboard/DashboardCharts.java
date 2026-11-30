package ips103.app.presentation.swing.dashboard;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import ips103.app.domain.value.FacilityType;

import ips103.app.presentation.utils.i18n.FacilityNames;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.dashboard.ClubDashboardService.DailySales;
import ips103.app.service.dashboard.ClubDashboardService.FacilityUse;
import ips103.app.service.dashboard.ClubDashboardService.PassSales;

/** Turns the metrics of the club into the rows of the charts of the dashboard. */
final class DashboardCharts {

    private DashboardCharts() {
    }

    /**
     * One bar per day with what the passes sold that day measure, beside the same day
     * of the period before when there is one: the first with the first, and so on.
     *
     * @param sales   the sales of every day.
     * @param before  the sales of the period before, empty when not compared.
     * @param measure what the bars measure.
     * @return the bars, first day first.
     */
    static List<BarChart.Bar> salesBars(PassSales sales, Optional<PassSales> before, SalesMeasure measure) {
        List<DailySales> days = sales.perDay();
        List<DailySales> earlier = before.map(PassSales::perDay).orElse(List.of());
        return IntStream.range(0, days.size())
                .mapToObj(index -> barOf(days.get(index),
                        index < earlier.size() ? Optional.of(earlier.get(index)) : Optional.empty(), measure))
                .toList();
    }

    /**
     * One meter per facility of the types chosen with the share of it that was used,
     * marking the share of the period before when there is one.
     *
     * @param uses       the use of every facility.
     * @param types      the types of facility shown.
     * @param before     the use of every facility in the period before, empty when not compared.
     * @param beforeName the name of the period before, as it is written.
     * @return the meters, in the order of the facilities.
     */
    static List<MeterBars.Meter> useMeters(List<FacilityUse> uses, Set<FacilityType> types,
            Optional<List<FacilityUse>> before, String beforeName) {
        Map<Long, FacilityUse> earlier = before.orElse(List.of()).stream()
                .collect(Collectors.toMap(FacilityUse::facilityId, Function.identity()));
        return uses.stream().filter(use -> types.contains(use.type()))
                .map(use -> meterOf(use, Optional.ofNullable(earlier.get(use.facilityId())), beforeName)).toList();
    }

    private static BarChart.Bar barOf(DailySales day, Optional<DailySales> before, SalesMeasure measure) {
        String tooltip = tooltipOf(day);
        return new BarChart.Bar(DashboardTexts.dayOfMonth(day.day()), measure.of(day),
                before.map(earlier -> OptionalDouble.of(measure.of(earlier))).orElse(OptionalDouble.empty()),
                before.map(earlier -> Messages.format("dashboard.chart.before", tooltip, tooltipOf(earlier)))
                        .orElse(tooltip));
    }

    private static String tooltipOf(DailySales day) {
        return Messages.format("dashboard.revenue.tooltip", DashboardTexts.day(day.day()), day.sold(),
                DashboardTexts.money(day.revenueCents()));
    }

    private static MeterBars.Meter meterOf(FacilityUse use, Optional<FacilityUse> before, String beforeName) {
        String name = FacilityNames.of(use.name());
        String tooltip = Messages.format("dashboard.use.hours", name, use.bookedHours(), use.openHours());
        return new MeterBars.Meter(name, use.rate(),
                before.map(earlier -> OptionalDouble.of(earlier.rate())).orElse(OptionalDouble.empty()),
                DashboardTexts.percent(use.rate()),
                before.map(earlier -> Messages.format("dashboard.chart.before", tooltip, Messages
                        .format("dashboard.use.before", beforeName, DashboardTexts.percent(earlier.rate()))))
                        .orElse(tooltip));
    }
}
