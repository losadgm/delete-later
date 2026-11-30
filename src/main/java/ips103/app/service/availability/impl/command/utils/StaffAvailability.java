package ips103.app.service.availability.impl.command.utils;

import java.util.List;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.LeaveRequest;
import ips103.app.domain.entity.Schedule;
import ips103.app.domain.entity.WorkPeriod;
import ips103.app.domain.value.TimeRange;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.availability.EmployeeAvailability;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;

/**
 * Works out the shift and the status of an employee for a time range.
 */
public final class StaffAvailability {

    private StaffAvailability() {
    }

    /**
     * @param work     operations available during the command.
     * @param employee employee to check.
     * @param range    day and time range to check.
     * @return the shift of that day and the status for that range.
     * @throws BusinessException if the schedule of the employee does not exist.
     */
    public static EmployeeAvailability of(UnitOfWork work, Employee employee, TimeRange range)
            throws BusinessException {
        Schedule schedule = BusinessChecks.requirePresent(work.forSchedules().findById(employee.getScheduleId()),
                "Schedule " + employee.getScheduleId() + " does not exist");
        List<LeaveRequest> requests = work.forLeaveRequests().findByEmployee(employee.getId());
        WorkPeriod shift = schedule.periodOn(range.day().getDayOfWeek()).orElse(null);
        return new EmployeeAvailability(employee, shift, schedule.statusAt(range, requests));
    }
}