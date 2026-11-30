package ips103.app.presentation.swing.dashboard;

import ips103.app.service.dashboard.ClubDashboardService.DailySales;

/** What the bars of the pass sales measure each day. */
enum SalesMeasure {
    /** What the passes sold brought in. */
    REVENUE,
    /** How many passes were sold. */
    PASSES;

    /**
     * The value of a day.
     *
     * @param day the sales of the day.
     * @return its revenue in euro cents, or the passes sold.
     */
    double of(DailySales day) {
        return this == REVENUE ? day.revenueCents() : day.sold();
    }

    /**
     * Writes a value of the scale.
     *
     * @param value the value.
     * @return an amount without cents, or a number of passes.
     */
    String scale(double value) {
        return this == REVENUE ? DashboardTexts.wholeMoney(value) : DashboardTexts.decimal(value);
    }
}
