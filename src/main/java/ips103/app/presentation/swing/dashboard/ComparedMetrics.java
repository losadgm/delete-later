package ips103.app.presentation.swing.dashboard;

import ips103.app.domain.value.ReportingPeriod;
import ips103.app.service.dashboard.ClubDashboardService.ClubMetrics;

/**
 * The metrics of a period beside those of the period before, to tell how each
 * figure changed.
 *
 * @param period   the week, month, year or days measured.
 * @param current  the metrics of the period.
 * @param previous the metrics of the period before, of the same kind.
 */
public record ComparedMetrics(ReportingPeriod period, ClubMetrics current, ClubMetrics previous) {

    /**
     * Checks the parts.
     *
     * @param period   the period measured.
     * @param current  its metrics.
     * @param previous the metrics of the period before.
     */
    public ComparedMetrics {
        assert period != null && current != null && previous != null : "both periods are needed";
    }
}
