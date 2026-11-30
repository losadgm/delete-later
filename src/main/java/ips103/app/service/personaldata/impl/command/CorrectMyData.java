package ips103.app.service.personaldata.impl.command;

import java.time.LocalDateTime;

import ips103.app.domain.entity.Person;
import ips103.app.domain.entity.PersonalDataRequest;
import ips103.app.domain.validation.personaldata.CorrectionFacts;
import ips103.app.domain.validation.personaldata.CorrectionPolicy;
import ips103.app.domain.value.PersonalDataRight;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.personaldata.PersonalDataService.Correction;
import ips103.app.service.personaldata.impl.command.utils.PendingRequests;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that corrects the personal data of the person who sends it, and asks the
 * administrator for the change of NIF, which the person cannot make on their own.
 */
@RequiresPermission(Permission.RECTIFY_OWN_DATA)
public final class CorrectMyData implements Command<Person>, RequiresSelf {
    private final long personId;
    private final Correction correction;
    private final LocalDateTime now;

    /**
     * Creates the command.
     *
     * @param personId   person whose data are corrected.
     * @param correction the data as the person wants them.
     * @param now        when.
     */
    public CorrectMyData(long personId, Correction correction, LocalDateTime now) {
        assert personId > 0 : "person id must be positive: " + personId;
        assert correction != null && now != null : "the correction and the time cannot be null";
        this.personId = personId;
        this.correction = correction.trimmed();
        this.now = now;
    }

    /** {@inheritDoc} */
    @Override
    public Owner owner() {
        return Owner.fromPersonId(personId);
    }

    /**
     * Checks every rule at once, then saves what changed: the data, recorded as a
     * correction, and a new NIF, recorded as a request for the administrator.
     *
     * @param work operations available during the command.
     * @return the person as saved.
     * @throws BusinessException if there is no such person or a rule is broken.
     */
    @Override
    public Person execute(UnitOfWork work) throws BusinessException {
        Person person = BusinessChecks.requirePresent(work.forPeople().findById(personId),
                "There is no person " + personId);
        CorrectionFacts facts = factsOf(work, person);
        BusinessChecks.check(CorrectionPolicy.TO_CORRECT.check(facts));

        if (!correction.sameAs(person)) {
            // The version the person read: a change made meanwhile is not overwritten.
            person.setVersion(correction.version());
            person.setName(correction.name());
            person.setSurname(correction.surname());
            person.setEmail(correction.email());
            person.setAddressLine1(correction.addressLine1());
            person.setAddressLine2(correction.addressLine2());
            work.forPeople().update(person);
            work.forPersonalDataRequests()
                    .save(PersonalDataRequest.done(personId, PersonalDataRight.RECTIFY, personId, now));
        }
        if (facts.changesTheNif())
            work.forPersonalDataRequests().save(PersonalDataRequest.pending(personId, PersonalDataRight.CHANGE_NIF,
                    personId, now, correction.nif()));
        return person;
    }

    private CorrectionFacts factsOf(UnitOfWork work, Person person) {
        boolean emailTaken = work.forEmployees().findByEmail(correction.email())
                .filter(other -> other.getPersonId() != personId).isPresent();
        boolean nifTaken = work.forPeople().findByNif(correction.nif())
                .filter(other -> other.getId() != personId).isPresent();
        return new CorrectionFacts(correction.name(), correction.surname(), correction.email(),
                correction.addressLine1(), emailTaken, correction.nif(), person.getNif(), nifTaken,
                PendingRequests.of(work, personId, PersonalDataRight.CHANGE_NIF).isPresent());
    }
}
