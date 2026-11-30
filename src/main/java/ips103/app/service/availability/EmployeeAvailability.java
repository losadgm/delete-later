package ips103.app.service.availability;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.WorkPeriod;
import ips103.app.domain.value.AvailabilityStatus;

/**
 * Availability of an employee at the moment asked.
 *
 * @param employee the employee.
 * @param shift    work period of the employee that day, null when it does not work that day.
 * @param status   whether it is working, not working or on holiday for the range.
 */
public record EmployeeAvailability(Employee employee, WorkPeriod shift, AvailabilityStatus status) {
}