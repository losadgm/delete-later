package ips103.app.service.personaldata.impl.command;

import java.time.LocalDateTime;

import ips103.app.domain.entity.Person;
import ips103.app.domain.entity.PersonalDataRequest;
import ips103.app.domain.validation.personaldata.ErasurePolicy;
import ips103.app.domain.value.PersonalDataRight;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.auth.session.Session;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.personaldata.impl.command.utils.Erasure;
import ips103.app.service.personaldata.impl.command.utils.Acting;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that records, on behalf of a person, that they asked for their data to be
 * erased: someone without an account asks at the desk or by email.
 */
@RequiresPermission(Permission.MANAGE_PERSONAL_DATA)
public final class RegisterErasure implements Command<PersonalDataRequest> {
    private final String nif;
    private final Session session;
    private final LocalDateTime now;

    /**
     * Creates the command.
     *
     * @param nif     NIF of the person whose data are to be erased.
     * @param session session of the administrator who records it.
     * @param now     when.
     */
    public RegisterErasure(String nif, Session session, LocalDateTime now) {
        assert nif != null : "the NIF cannot be null, but empty";
        assert session != null && now != null : "the session and the time cannot be null";
        this.nif = nif;
        this.session = session;
        this.now = now;
    }

    /**
     * Finds the person by their NIF and records the request on their behalf.
     *
     * @param work operations available during the command.
     * @return the request, pending.
     * @throws BusinessException if nobody has that NIF, their data are already erased
     *                           or asked to be, or the session holds nobody.
     */
    @Override
    public PersonalDataRequest execute(UnitOfWork work) throws BusinessException {
        long actedBy = Acting.personOf(session);
        Person person = BusinessChecks.requirePresent(work.forPeople().findByNif(nif.trim()), "nif",
                "personaldata.person.notFound");
        Erasure erasure = Erasure.of(work, person.getId());
        // The administrator confirms on the person's behalf, so the confirmation holds by itself.
        BusinessChecks.check(ErasurePolicy.TO_REQUEST.check(erasure.requestFacts(work, erasure.confirmation())));
        return work.forPersonalDataRequests()
                .save(PersonalDataRequest.pending(person.getId(), PersonalDataRight.ERASE, actedBy, now, ""));
    }
}
