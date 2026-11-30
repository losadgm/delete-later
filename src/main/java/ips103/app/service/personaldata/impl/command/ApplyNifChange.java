package ips103.app.service.personaldata.impl.command;

import java.time.LocalDateTime;

import ips103.app.domain.entity.Person;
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
 * Command that gives a person the NIF they asked for.
 */
@RequiresPermission(Permission.MANAGE_PERSONAL_DATA)
public final class ApplyNifChange implements Command<Boolean> {
    private final long requestId;
    private final Session session;
    private final LocalDateTime now;

    /**
     * Creates the command.
     *
     * @param requestId request of change of NIF.
     * @param session   session of the administrator who applies it.
     * @param now       when.
     */
    public ApplyNifChange(long requestId, Session session, LocalDateTime now) {
        assert requestId > 0 : "request id must be positive: " + requestId;
        assert session != null && now != null : "the session and the time cannot be null";
        this.requestId = requestId;
        this.session = session;
        this.now = now;
    }

    /**
     * Checks that the request still waits and the NIF is still free, and changes it.
     *
     * @param work operations available during the command.
     * @return {@code true} once the NIF is changed.
     * @throws BusinessException if there is no such request, it is no longer
     *                           pending, someone took the NIF meanwhile or the
     *                           session holds nobody.
     */
    @Override
    public Boolean execute(UnitOfWork work) throws BusinessException {
        long resolvedBy = Acting.personOf(session);
        PersonalDataRequest request = NifChange.requestOf(work, requestId);
        BusinessChecks.check(CorrectionPolicy.TO_APPLY.check(NifChange.factsFor(work, request)));
        Person person = BusinessChecks.requirePresent(work.forPeople().findById(request.getPersonId()),
                "There is no person " + request.getPersonId());
        person.setNif(request.getDetail());
        work.forPeople().update(person);
        request.resolve(PersonalDataRequestStatus.DONE, resolvedBy, now);
        work.forPersonalDataRequests().update(request);
        return true;
    }
}
