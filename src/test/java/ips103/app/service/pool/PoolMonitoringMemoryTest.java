package ips103.app.service.pool;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.Test;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.entity.User;
import ips103.app.domain.entity.User.Role;
import ips103.app.domain.value.FacilityType;
import ips103.app.domain.value.PoolReadings;
import ips103.app.domain.value.WorkdayType;
import ips103.app.persistence.memory.InMemoryCommandExecutor;
import ips103.app.persistence.memory.InMemoryUnitOfWork;
import ips103.app.service.auth.session.Principal;
import ips103.app.service.exceptions.BusinessException;

/** Confirms the in-memory adapter participates in the same service and rollback flow. */
class PoolMonitoringMemoryTest {
    @Test
    void repeatedWaterReportsAndTheirTicketUpdatesRollBackWithTheMeasurement() throws Exception {
        var work = new InMemoryUnitOfWork();
        long team = work.forWorkTeams().create("Pool team");
        var commands = new InMemoryCommandExecutor(work);
        var employee = work.forEmployees().save(new Employee(0, 0, "22222222J", "Ada", "Employee",
                "ada@example.com", "Street 1", "", 0, team, true, 0, 0));
        var pool = new Facility();
        pool.setName("Pool");
        pool.setType(FacilityType.POOL);
        pool.setWorkTeamId(team);
        work.forFacilities().add(pool);
        var root = new CompositionRoot(commands);
        root.session.login(Principal.fromEmployee(
                new User(1, 1, employee.getPersonId(), "ada", Role.OPERATOR), employee.getId()));
        var readings = new PoolReadings(new BigDecimal("10"), BigDecimal.ONE, new BigDecimal("100"),
                new BigDecimal("40"), new BigDecimal("200"));
        root.poolMonitoring.recordMeasurement(pool.getId(), readings);
        var latest = root.poolMonitoring.recordMeasurement(pool.getId(), readings);
        var ticket = work.forTickets().findUnclosed().get(0);
        assertEquals(1, work.forTickets().count());
        assertEquals(2, work.forTickets().commentCount(ticket.getId()));
        assertThrows(BusinessException.class, () -> commands.execute(transaction -> {
            new ips103.app.service.pool.impl.command.RecordMeasurement(
                    employee.getId(), pool.getId(), readings, root.clock).execute(transaction);
            throw new BusinessException("Failure after the automatic report was appended");
        }));
        assertEquals(latest, root.poolMonitoring.latestMeasurement(pool.getId()).orElseThrow());
        assertEquals(ticket, work.forTickets().findById(ticket.getId()).orElseThrow());
        assertEquals(2, work.forTickets().commentCount(ticket.getId()));
    }

    @Test
    void savesWithCurrentEmployeeAndRestoresMeasurementsOnTransactionFailure() throws Exception {
        var work = new InMemoryUnitOfWork();
        long team = work.forWorkTeams().create("Pool team");
        var commands = new InMemoryCommandExecutor(work);
        var schedule = work.forSchedules().save(new Schedule(0, 0, WorkdayType.FULL_TIME, List.of()));
        var first = work.forEmployees().save(new Employee(0, 0, "22222222J", "Ada", "Employee",
                "ada@example.com", "Street 1", "", schedule.getId(), team, true, 0, 0));
        var second = work.forEmployees().save(new Employee(0, 0, "33333333P", "Grace", "Employee",
                "grace@example.com", "Street 2", "", schedule.getId(), team, true, 0, 0));
        Facility pool = new Facility();
        pool.setName("Pool");
        pool.setType(FacilityType.POOL);
        pool.setWorkTeamId(team);
        work.forFacilities().add(pool);
        var root = new CompositionRoot(commands);
        root.session.login(Principal.fromEmployee(new User(1, 1, first.getPersonId(), "ada", Role.OPERATOR), first.getId()));
        var now = LocalDateTime.of(2026, 11, 9, 10, 30);
        root.clock.set(now, ZoneOffset.UTC);
        var readings = new PoolReadings(new BigDecimal("7.2"), BigDecimal.ONE, new BigDecimal("100"),
                new BigDecimal("40"), new BigDecimal("200"));
        assertTrue(root.poolMonitoring.latestMeasurement(pool.getId()).isEmpty());
        var saved = root.poolMonitoring.recordMeasurement(pool.getId(), readings);
        assertEquals(first.getId(), saved.employeeId());
        assertThrows(BusinessException.class, () -> commands.execute(transaction -> {
            transaction.forPoolMeasurements().save(pool.getId(), first.getId(), now.plusHours(1), readings);
            throw new BusinessException("Simulated failure after measurement insert");
        }));
        assertEquals(saved, root.poolMonitoring.latestMeasurement(pool.getId()).orElseThrow());
        root.session.login(Principal.fromEmployee(
                new User(2, 1, second.getPersonId(), "grace", Role.OPERATOR), second.getId()));
        var next = root.poolMonitoring.recordMeasurement(pool.getId(), readings);
        assertEquals(second.getId(), next.employeeId());
        assertEquals(saved.id() + 1, next.id());
        assertEquals(next, root.poolMonitoring.latestMeasurement(pool.getId()).orElseThrow());
    }
}
