package ips103.app.service.timeoff.impl;

import java.time.LocalDate;
import java.util.List;

import ips103.app.domain.entity.LeaveRequest;
import ips103.app.domain.value.LeaveRequestType;
import ips103.app.service.CommandExecutor;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.timeoff.TimeOffRequestService;
import ips103.app.service.timeoff.impl.command.CancelTimeOff;
import ips103.app.service.timeoff.impl.command.FindTimeOffRequests;
import ips103.app.service.timeoff.impl.command.RemainingPtoDays;
import ips103.app.service.timeoff.impl.command.RequestTimeOff;

/**
 * Service that opens, requests and cancels the PTO of the signed-in employee.
 */
public class TimeOffRequestServiceImpl implements TimeOffRequestService {
    private final CommandExecutor cx;

    /**
     * Creates the service.
     *
     * @param cx executor that runs the commands.
     */
    public TimeOffRequestServiceImpl(CommandExecutor cx) {
        this.cx = cx;
    }

    /** {@inheritDoc} */
    @Override
    public List<LeaveRequest> requestsOf(long employeeId) throws BusinessException {
        return cx.execute(new FindTimeOffRequests(employeeId));
    }

    /** {@inheritDoc} */
    @Override
    public int remainingDays(long employeeId, int year, LeaveRequestType type) throws BusinessException {
        return cx.execute(new RemainingPtoDays(employeeId, year, type));
    }

    /** {@inheritDoc} */
    @Override
    public LeaveRequest requestTimeOff(long employeeId, LocalDate startDate, LocalDate endDate, LeaveRequestType type)
            throws BusinessException {
        return cx.execute(new RequestTimeOff(employeeId, startDate, endDate, type));
    }

    /** {@inheritDoc} */
    @Override
    public void cancelRequest(long employeeId, long requestId, int version) throws BusinessException {
        cx.execute(new CancelTimeOff(employeeId, requestId, version));
    }
}
