package ips103.app.service.personaldata.impl.command;

import java.time.LocalDateTime;

import ips103.app.domain.entity.PersonalDataRequest;
import ips103.app.domain.value.PersonalDataRight;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.guard.RequiresSelf;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.personaldata.PersonalDataService.PersonalData;
import ips103.app.service.personaldata.impl.command.utils.PersonalDataReader;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that reads everything the club holds about a person and records that
 * they asked for it.
 */
@RequiresPermission(Permission.VIEW_OWN_DATA)
public final class FindPersonalData implements Command<PersonalData>, RequiresSelf {
    private final long personId;
    private final LocalDateTime now;

    /**
     * Creates the command.
     *
     * @param personId person whose data are read.
     * @param now      when the person asks for them.
     */
    public FindPersonalData(long personId, LocalDateTime now) {
        assert personId > 0 : "person id must be positive: " + personId;
        assert now != null : "the time cannot be null";
        this.personId = personId;
        this.now = now;
    }

    /** {@inheritDoc} */
    @Override
    public Owner owner() {
        return Owner.fromPersonId(personId);
    }

    /**
     * Records the access and reads the data of the person, each role with what
     * hangs from it.
     *
     * @param work operations available during the command.
     * @return the data of the person.
     * @throws BusinessException if there is no such person.
     */
    @Override
    public PersonalData execute(UnitOfWork work) throws BusinessException {
        BusinessChecks.requirePresent(work.forPeople().findById(personId), "There is no person " + personId);
        work.forPersonalDataRequests()
                .save(PersonalDataRequest.done(personId, PersonalDataRight.ACCESS, personId, now));
        return PersonalDataReader.read(work, personId);
    }
}
