package ips103.app.service.personaldata.impl.command;

import java.time.LocalDateTime;

import ips103.app.domain.entity.PersonalDataRequest;
import ips103.app.domain.validation.personaldata.ErasurePolicy;
import ips103.app.domain.value.PersonalDataRight;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.personaldata.impl.command.utils.Erasure;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that asks the administrator to erase the data of the person who sends it.
 */
@RequiresPermission(Permission.REQUEST_ERASURE)
public final class RequestErasure implements Command<PersonalDataRequest>, RequiresSelf {
    private final long personId;
    private final String confirmation;
    private final LocalDateTime now;

    /**
     * Creates the command.
     *
     * @param personId     person whose data are to be erased.
     * @param confirmation what the person typed to confirm: their username.
     * @param now          when they ask for it.
     */
    public RequestErasure(long personId, String confirmation, LocalDateTime now) {
        assert personId > 0 : "person id must be positive: " + personId;
        assert confirmation != null : "the confirmation cannot be null, but empty";
        assert now != null : "the time cannot be null";
        this.personId = personId;
        this.confirmation = confirmation;
        this.now = now;
    }

    /** {@inheritDoc} */
    @Override
    public Owner owner() {
        return Owner.fromPersonId(personId);
    }

    /**
     * Checks the rules of asking for an erasure and records the request.
     *
     * @param work operations available during the command.
     * @return the request, pending.
     * @throws BusinessException if there is no such person, their data are already
     *                           erased or asked to be, or the confirmation does not
     *                           match.
     */
    @Override
    public PersonalDataRequest execute(UnitOfWork work) throws BusinessException {
        Erasure erasure = Erasure.of(work, personId);
        BusinessChecks.check(ErasurePolicy.TO_REQUEST.check(erasure.requestFacts(work, confirmation)));
        return work.forPersonalDataRequests()
                .save(PersonalDataRequest.pending(personId, PersonalDataRight.ERASE, personId, now, ""));
    }
}
