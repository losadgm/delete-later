package ips103.app.service.timeoff.impl.command;

import java.util.Objects;

import ips103.app.domain.value.LeaveRequestType;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.validation.TimeOffPolicy;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that returns the remaining PTO days of an employee in a year.
 */
@RequiresPermission(Permission.VIEW_OWN_TIME_OFF)
public final class RemainingPtoDays implements Command<Integer>, RequiresSelf {
    private final long employeeId;
    private final int year;
    private final LeaveRequestType type;

    /**
     * Creates the command.
     *
     * @param employeeId employee to inspect.
     * @param year       year to inspect.
     * @param type       category to inspect.
     */
    public RemainingPtoDays(long employeeId, int year, LeaveRequestType type) {
        assert employeeId > 0 : "employee id must be positive: " + employeeId;
        this.employeeId = employeeId;
        this.year = year;
        this.type = Objects.requireNonNull(type, "type cannot be null");
    }

    /** {@inheritDoc} */
    @Override
    public Owner owner() {
        return Owner.fromEmployeeId(employeeId);
    }

    /**
     * Counts the days taken in the year and subtracts them from the allowance.
     *
     * @param work operations available during the command.
     * @return the remaining days, never below zero.
     * @throws BusinessException if the employee or its schedule does not exist.
     */
    @Override
    public Integer execute(UnitOfWork work) throws BusinessException {
        Employee employee = BusinessChecks.requirePresent(work.forEmployees().findById(employeeId),
                "employeeId", "timeOff.employee.missing");
        Schedule schedule = BusinessChecks.requirePresent(work.forSchedules().findById(employee.getScheduleId()),
                "schedule", "timeOff.schedule.missing");
        int used = TimeOffPolicy.usedDays(work.forLeaveRequests().findByEmployee(employeeId),
                schedule, year, type);
        return Math.max(0, type.daysPerYear() - used);
    }
}
