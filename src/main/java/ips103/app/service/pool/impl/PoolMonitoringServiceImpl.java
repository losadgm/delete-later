package ips103.app.service.pool.impl;

import java.time.Clock;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.PoolMeasurement;
import ips103.app.domain.value.PoolReadings;
import ips103.app.service.CommandExecutor;
import ips103.app.service.auth.session.Session;
import ips103.app.service.exceptions.AccessDeniedException;
import ips103.app.service.exceptions.AccessDeniedException.Reason;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.pool.PoolMonitoringService;
import ips103.app.service.pool.impl.command.ListPools;
import ips103.app.service.pool.impl.command.FindLatestMeasurement;
import ips103.app.service.pool.impl.command.RecordMeasurement;

/** Derives the author from the current session rather than caller-supplied data. */
public final class PoolMonitoringServiceImpl implements PoolMonitoringService {
    private final CommandExecutor commands;
    private final Session session;
    private final Clock clock;

    public PoolMonitoringServiceImpl(CommandExecutor commands, Session session, Clock clock) {
        this.commands = commands;
        this.session = session;
        this.clock = clock;
    }

    @Override
    public List<Facility> listPools() throws BusinessException {
        return commands.execute(new ListPools(employeeId()));
    }

    @Override
    public Optional<PoolMeasurement> latestMeasurement(long poolId) throws BusinessException {
        return commands.execute(new FindLatestMeasurement(employeeId(), poolId));
    }

    @Override
    public PoolMeasurement recordMeasurement(long poolId, PoolReadings readings) throws BusinessException {
        return commands.execute(new RecordMeasurement(employeeId(), poolId, readings, clock));
    }

    private long employeeId() throws AccessDeniedException {
        if (session.user().isEmpty())
            throw new AccessDeniedException(Reason.NO_SESSION, "Sign in first");
        return session.employeeId().orElseThrow(() ->
                new AccessDeniedException(Reason.NOT_INVOLVED, "Pool monitoring requires an employee"));
    }
}
