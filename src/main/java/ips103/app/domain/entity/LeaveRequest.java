package ips103.app.domain.entity;

import java.time.LocalDate;

import ips103.app.domain.validation.ValidationResult;
import ips103.app.domain.value.LeaveRequestStatus;
import ips103.app.domain.value.LeaveRequestType;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

/** PTO request made by an employee for one day or a date range. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LeaveRequest {
    private long id;
    private int version;
    private long employeeId;
    @NonNull
    private LocalDate startDate;
    @NonNull
    private LocalDate endDate;
    @NonNull
    private LeaveRequestStatus status = LeaveRequestStatus.PENDING;
    @NonNull
    private LeaveRequestType type;

    /** Current employee name, populated for administrator review. */
    private String employeeName = "";
    /** Current employee surname, populated for administrator review. */
    private String employeeSurname = "";

    /** Creates a request without the optional employee names used by administrator review. */
    public LeaveRequest(long id, int version, long employeeId, LocalDate startDate, LocalDate endDate,
            LeaveRequestStatus status, LeaveRequestType type) {
        this(id, version, employeeId, startDate, endDate, status, type, "", "");
    }

    /**
     * Returns whether the request, once approved, keeps the employee away on a day.
     *
     * @param date the day to check.
     * @return whether it is approved and its dates, both included, hold the day.
     */
    public boolean keepsAwayOn(LocalDate date) {
        assert date != null : "the day cannot be null";
        return status == LeaveRequestStatus.APPROVED && !date.isBefore(startDate) && !date.isAfter(endDate);
    }

    public ValidationResult validate() {
        ValidationResult result = ValidationResult.valid();
        if (type == null)
            result.add("type", "leaveRequest.type.required");
        if (employeeId <= 0)
            result.add("employeeId", "leaveRequest.employee.required");
        if (startDate == null || endDate == null) {
            result.add("date", "leaveRequest.dates.required");
            return result;
        }
        if (endDate.isBefore(startDate))
            result.add("endDate", "leaveRequest.dates.order");
        return result;
    }

    /**
     * @param day day to check.
     * @return whether the request includes that day (both ends included).
     */
    public boolean covers(LocalDate day) {
        assert day != null : "the day cannot be null";
        return !day.isBefore(startDate) && !day.isAfter(endDate);
    }
}
