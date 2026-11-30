package ips103.app.persistence;

import java.util.List;

import ips103.app.domain.entity.LeaveRequest;
import ips103.app.domain.value.LeaveRequestStatus;

/**
 * Access to employee PTO requests.
 */
public interface LeaveRequests {

    /**
     * All requests with current employee names, pending before decided and newest submissions first in each group.
     * Includes both categories, past dates and inactive employees.
     */
    List<LeaveRequest> findAll();

    /**
     * Changes a pending request to APPROVED or DENIED if its version still matches.
     * Increments the stored version on success and preserves the request in history.
     *
     * @return false if the request is missing, no longer pending or has a different version.
     * @throws IllegalArgumentException if the decision is not APPROVED or DENIED.
     */
    boolean decidePending(long requestId, int version, LeaveRequestStatus decision);

    /**
     * Saves a PTO request.
     *
     * @param request request to save; the assigned id and version are set on it.
     * @return saved request.
     */
    LeaveRequest save(LeaveRequest request);

    /**
     * Returns all requests of an employee.
     *
     * @param employeeId employee id.
     * @return requests ordered by start date descending.
     */
    List<LeaveRequest> findByEmployee(long employeeId);

    /**
     * Returns requests of an employee that overlap the date range.
     *
     * @param employeeId employee id.
     * @param request    range to compare against.
     * @return overlapping requests.
     */
    List<LeaveRequest> findOverlapping(long employeeId, LeaveRequest request);
    /** Deletes a pending request only if its owner and version match. */
    boolean deletePending(long employeeId, long requestId, int version);
}

