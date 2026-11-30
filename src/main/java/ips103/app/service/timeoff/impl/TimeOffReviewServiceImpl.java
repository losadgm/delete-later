package ips103.app.service.timeoff.impl;

import java.util.List;

import ips103.app.domain.value.LeaveRequestStatus;
import ips103.app.domain.entity.LeaveRequest;
import ips103.app.service.CommandExecutor;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.timeoff.TimeOffReviewService;
import ips103.app.service.timeoff.impl.command.DecideTimeOff;
import ips103.app.service.timeoff.impl.command.FindAllTimeOffRequests;
import ips103.app.service.timeoff.impl.command.PreviewTimeOffGrant;

/** Runs administrator review commands through the application's guarded executor. */
public final class TimeOffReviewServiceImpl implements TimeOffReviewService {
    private final CommandExecutor commands;

    /** Creates the service over the executor shared with the other use cases. */
    public TimeOffReviewServiceImpl(CommandExecutor commands) {
        assert commands != null : "the executor cannot be null";
        this.commands = commands;
    }

    /** {@inheritDoc} */
    @Override
    public List<LeaveRequest> requests() throws BusinessException {
        return commands.execute(new FindAllTimeOffRequests());
    }

    /** {@inheritDoc} */
    @Override
    public void grantRequest(long requestId, int version) throws BusinessException {
        commands.execute(new DecideTimeOff(requestId, version, LeaveRequestStatus.APPROVED));
    }

    @Override
    public List<LeaveRequest> previewGrant(long requestId, int version) throws BusinessException {
        return commands.execute(new PreviewTimeOffGrant(requestId, version));
    }

    @Override
    public void grantRequest(long requestId, int version, List<LeaveRequest> confirmedConflicts) throws BusinessException {
        commands.execute(new DecideTimeOff(requestId, version, LeaveRequestStatus.APPROVED, confirmedConflicts));
    }

    /** {@inheritDoc} */
    @Override
    public void denyRequest(long requestId, int version) throws BusinessException {
        commands.execute(new DecideTimeOff(requestId, version, LeaveRequestStatus.DENIED));
    }
}
