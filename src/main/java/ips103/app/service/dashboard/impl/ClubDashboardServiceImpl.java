package ips103.app.service.dashboard.impl;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

import ips103.app.service.CommandExecutor;
import ips103.app.service.dashboard.ClubDashboardService;
import ips103.app.service.dashboard.impl.command.ReadClubMetrics;
import ips103.app.service.exceptions.BusinessException;

/**
 * Use cases of the club dashboard, run through the executor of the composition.
 */
public class ClubDashboardServiceImpl implements ClubDashboardService {

    private final CommandExecutor cx;
    private final Clock clock;

    /**
     * Creates the service.
     *
     * @param cx    executor that runs the commands.
     * @param clock clock that tells what has already happened.
     */
    public ClubDashboardServiceImpl(CommandExecutor cx, Clock clock) {
        assert cx != null && clock != null : "the executor and the clock are needed";
        this.cx = cx;
        this.clock = clock;
    }

    /** {@inheritDoc} */
    @Override
    public ClubMetrics metrics(LocalDate from, LocalDate to) throws BusinessException {
        return cx.execute(new ReadClubMetrics(from, to, LocalDateTime.now(clock)));
    }
}
