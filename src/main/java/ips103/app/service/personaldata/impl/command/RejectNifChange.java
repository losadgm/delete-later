package ips103.app.service.personaldata.impl.command;

import java.time.LocalDateTime;

import ips103.app.domain.entity.PersonalDataRequest;
import ips103.app.domain.validation.personaldata.CorrectionPolicy;
import ips103.app.domain.value.PersonalDataRequestStatus;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.auth.session.Session;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.personaldata.impl.command.utils.Acting;
import ips103.app.service.personaldata.impl.command.utils.NifChange;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that turns down a change of NIF, for instance because the document shown
 * does not match.
 */
@RequiresPermission(Permission.MANAGE_PERSONAL_DATA)
public final class RejectNifChange implements Command<Boolean> {
    private final long requestId;
    private final Session session;
    private final LocalDateTime now;

    /**
     * Creates the command.
     *
     * @param requestId request of change of NIF.
     * @param session   session of the administrator who turns it down.
     * @param now       when.
     */
    public RejectNifChange(long requestId, Session session, LocalDateTime now) {
        assert requestId > 0 : "request id must be positive: " + requestId;
        assert session != null && now != null : "the session and the time cannot be null";
        this.requestId = requestId;
        this.session = session;
        this.now = now;
    }

    /**
     * Turns the request down, leaving the NIF as it was.
     *
     * @param work operations available during the command.
     * @return {@code true} once it is turned down.
     * @throws BusinessException if there is no such request, it is no longer
     *                           pending or the session holds nobody.
     */
    @Override
    public Boolean execute(UnitOfWork work) throws BusinessException {
        long resolvedBy = Acting.personOf(session);
        PersonalDataRequest request = NifChange.requestOf(work, requestId);
        BusinessChecks.check(CorrectionPolicy.STILL_PENDING.check(NifChange.factsFor(work, request)));
        request.resolve(PersonalDataRequestStatus.REJECTED, resolvedBy, now);
        work.forPersonalDataRequests().update(request);
        return true;
    }
}
