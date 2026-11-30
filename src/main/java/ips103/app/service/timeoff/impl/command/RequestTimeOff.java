package ips103.app.service.timeoff.impl.command;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.LeaveRequest;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.validation.TimeOffPolicy;
import ips103.app.domain.validation.ValidationResult;
import ips103.app.domain.value.LeaveRequestStatus;
import ips103.app.domain.value.LeaveRequestType;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that validates and stores a PTO request of an employee.
 */
@RequiresPermission(Permission.REQUEST_TIME_OFF)
public final class RequestTimeOff implements Command<LeaveRequest>, RequiresSelf {
    private final long employeeId;
    private final LocalDate startDate;
    private final LocalDate endDate;
    private final LeaveRequestType type;

    /**
     * Creates the command.
     *
     * @param employeeId employee asking for the days.
     * @param startDate  first requested day.
     * @param endDate    last requested day.
     * @param type       requested leave category.
     */
    public RequestTimeOff(long employeeId, LocalDate startDate, LocalDate endDate, LeaveRequestType type) {
        assert employeeId > 0 : "employee id must be positive: " + employeeId;
        assert startDate != null : "the start date cannot be null";
        assert endDate != null : "the end date cannot be null";
        this.employeeId = employeeId;
        this.startDate = startDate;
        this.endDate = endDate;
        this.type = Objects.requireNonNull(type, "type cannot be null");
    }

    /** {@inheritDoc} */
    @Override
    public Owner owner() {
        return Owner.fromEmployeeId(employeeId);
    }

    /**
     * Checks the request against the PTO rules and stores it.
     *
     * @param work operations available during the command.
     * @return the stored request.
     * @throws BusinessException if the request breaks a business rule.
     */
    @Override
    public LeaveRequest execute(UnitOfWork work) throws BusinessException {
        LeaveRequest request = new LeaveRequest(0, 0, employeeId, startDate, endDate,
                LeaveRequestStatus.PENDING, type);
        ValidationResult validation = request.validate();
        BusinessChecks.check(validation);

        Employee employee = BusinessChecks.requirePresent(work.forEmployees().findById(employeeId),
                "employeeId", "timeOff.employee.missing");
        if (!employee.isActive())
            validation.add("employeeId", "timeOff.employee.inactive");

        Optional<Schedule> foundSchedule = work.forSchedules().findById(employee.getScheduleId());
        if (foundSchedule.isEmpty()) {
            validation.add("schedule", "timeOff.schedule.missing");
            BusinessChecks.check(validation);
        }
        Schedule schedule = foundSchedule.orElseThrow();

        Map<Long, Schedule> teammates = teammateSchedules(work, employee);
        TimeOffPolicy policy = new TimeOffPolicy(employee, schedule,
                work.forLeaveRequests().findByEmployee(employeeId), startDate, endDate, type, teammates,
                absences(work, teammates));
        validation.addAll(policy.validate());

        BusinessChecks.check(validation);
        return work.forLeaveRequests().save(request);
    }

    private static Map<Long, Schedule> teammateSchedules(UnitOfWork work, Employee employee) {
        Map<Long, Schedule> schedules = new LinkedHashMap<>();
        if (employee.getWorkTeamId() == null)
            return schedules;
        for (Employee teammate : work.forEmployees().findActiveByWorkTeam(employee.getWorkTeamId())) {
            if (teammate.getId() == employee.getId())
                continue;
            schedules.put(teammate.getId(), work.forSchedules().findById(teammate.getScheduleId())
                    .orElse(new Schedule()));
        }
        return schedules;
    }

    private static Map<Long, Set<LocalDate>> absences(UnitOfWork work, Map<Long, Schedule> teammates) {
        Map<Long, Set<LocalDate>> absences = new LinkedHashMap<>();
        for (long teammateId : teammates.keySet())
            absences.put(teammateId, work.forLeaveRequests().findByEmployee(teammateId).stream()
                    .filter(request -> request.getStatus() == LeaveRequestStatus.APPROVED)
                    .flatMap(request -> request.getStartDate().datesUntil(request.getEndDate().plusDays(1)))
                    .collect(Collectors.toSet()));
        return absences;
    }
}
