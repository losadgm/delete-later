package ips103.app.service.timeoff;

import java.time.LocalDate;
import java.util.List;

import ips103.app.domain.entity.LeaveRequest;
import ips103.app.domain.value.LeaveRequestType;
import ips103.app.service.exceptions.BusinessException;

/**
 * Use cases for employee PTO requests.
 * Every operation requires a session and can access only that user's employee,
 * including when the user is an administrator.
 */
public interface TimeOffRequestService {

    /**
     * Returns PTO requests of an employee.
     *
     * @param employeeId employee id.
     * @return requests.
     * @throws BusinessException if the operation fails.
     */
    List<LeaveRequest> requestsOf(long employeeId) throws BusinessException;

    /**
     * Returns remaining working days of the category in the calendar year.
     * Pending and approved requests reserve days; denied requests do not.
     *
     * @param employeeId employee id.
     * @param year year to inspect.
     * @param type leave category.
     * @return remaining days, never below zero.
     * @throws BusinessException if the operation fails.
     */
    int remainingDays(long employeeId, int year, LeaveRequestType type) throws BusinessException;

    /**
     * Requests a single day or an inclusive date range of the given category.
     *
     * @param employeeId employee id.
     * @param startDate first requested day.
     * @param endDate last requested day.
     * @param type leave category.
     * @return saved request.
     * @throws BusinessException if a business rule rejects the request.
     */
    LeaveRequest requestTimeOff(long employeeId, LocalDate startDate, LocalDate endDate, LeaveRequestType type)
            throws BusinessException;

    /**
     * Cancels a pending request belonging to the employee, checking its version.
     */
    void cancelRequest(long employeeId, long requestId, int version) throws BusinessException;
}
