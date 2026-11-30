package ips103.app.service.pool.impl.command;

import java.time.Clock;
import java.time.LocalDateTime;

import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.PoolMeasurement;
import ips103.app.domain.entity.Ticket;
import ips103.app.domain.validation.ValidationResult;
import ips103.app.domain.value.PoolReadings;
import ips103.app.domain.value.TicketType;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.ticket.impl.command.OpenTicket;
import ips103.app.service.utils.BusinessChecks;

/** Saves a complete, valid submission in the executor's transaction. */
@RequiresPermission(Permission.MONITOR_POOL)
public record RecordMeasurement(long employeeId, long poolId, PoolReadings readings, Clock clock)
        implements Command<PoolMeasurement>, RequiresSelf {
    @Override
    public PoolMeasurement execute(UnitOfWork work) throws BusinessException {
        var employee = PoolChecks.employee(work, employeeId);
        Facility pool = PoolChecks.pool(work, poolId, employee);
        BusinessChecks.check(readings == null
                ? ValidationResult.valid().add("readings", "pool.required") : readings.validate());
        Clock submissionClock = Clock.fixed(clock.instant(), clock.getZone());
        PoolMeasurement measurement = work.forPoolMeasurements().save(
                poolId, employeeId, LocalDateTime.now(submissionClock), readings);
        if (!readings.concerningParameters().isEmpty()) {
            var ticket = new Ticket();
            ticket.setFacilityId(poolId);
            ticket.setAuthorId(employeeId);
            ticket.setType(TicketType.POOL_WATER);
            ticket.setDescription(PoolWaterReport.summary(measurement));
            // Execute within this unit of work, so ticket/report failure rolls back the measurement.
            new OpenTicket(ticket, submissionClock, PoolWaterReport.details(measurement, pool, employee)).execute(work);
        }
        return measurement;
    }

    @Override
    public Owner owner() {
        return Owner.fromEmployeeId(employeeId);
    }
}
