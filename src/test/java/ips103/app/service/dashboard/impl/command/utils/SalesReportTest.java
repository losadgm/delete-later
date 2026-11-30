package ips103.app.service.dashboard.impl.command.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.Pass;
import ips103.app.domain.value.FacilityType;
import ips103.app.domain.value.PassBundle;
import ips103.app.domain.value.Period;
import ips103.app.service.dashboard.ClubDashboardService.DailySales;
import ips103.app.service.dashboard.ClubDashboardService.PassSales;

class SalesReportTest {
    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 2);

    @Test
    void addsUpThePassesAndWhatWasPaidDayByDay() {
        PassSales sales = SalesReport.of(List.of(paid(5, 450, MONDAY), paid(15, 1300, MONDAY),
                paid(10, 900, MONDAY.plusDays(2))), new Period(MONDAY, MONDAY.plusDays(2)));

        assertEquals(List.of(new DailySales(MONDAY, 2, 1750), new DailySales(MONDAY.plusDays(1), 0, 0),
                new DailySales(MONDAY.plusDays(2), 1, 900)), sales.perDay(), "a day without sales is at zero");
        assertEquals(3, sales.sold());
        assertEquals(2650, sales.revenueCents());
    }

    @Test
    void aPassWhosePaymentWasNotKeptBringsInThePriceOfItsBundle() {
        Pass legacy = new Pass(0, 0, 1, 10, 10, MONDAY, null, null, 1);

        assertEquals(PassBundle.TEN.priceCents(), SalesReport.of(List.of(legacy), new Period(MONDAY, MONDAY))
                .revenueCents());
    }

    @Test
    void addsUpThePassesOfEachTypeOfFacilityEveryTypeIncluded() {
        Pass gym = paid(10, 900, MONDAY);
        Pass pool = new Pass(0, 0, 1, 5, 5, MONDAY, 1L, 500, 2);
        Pass unknown = new Pass(0, 0, 1, 5, 5, MONDAY, 1L, 500, 99);

        Map<FacilityType, PassSales> sales = SalesReport.byType(List.of(gym, pool, unknown),
                Map.of(1L, FacilityType.GYM, 2L, FacilityType.POOL), new Period(MONDAY, MONDAY));

        assertEquals(List.of(FacilityType.values()), List.copyOf(sales.keySet()));
        assertEquals(900, sales.get(FacilityType.GYM).revenueCents());
        assertEquals(500, sales.get(FacilityType.POOL).revenueCents());
        assertEquals(0, sales.get(FacilityType.COURT).sold());
        assertEquals(1, sales.get(FacilityType.COURT).perDay().size(), "a type without sales still has its days");
    }

    private static Pass paid(int uses, int cents, LocalDate day) {
        return new Pass(0, 0, 1, uses, uses, day, 1L, cents, 1);
    }

    @Test
    void aRangeWithoutSalesHasEveryDayAtZero() {
        PassSales sales = SalesReport.of(List.of(), new Period(MONDAY, MONDAY.plusDays(6)));

        assertEquals(7, sales.perDay().size());
        assertEquals(0, sales.sold());
        assertEquals(0, sales.revenueCents());
    }
}
