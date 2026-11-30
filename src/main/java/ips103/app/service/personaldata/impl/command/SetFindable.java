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
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that lets a person object to other members finding them and adding them
 * to a booking, or withdraw the objection.
 */
@RequiresPermission(Permission.OBJECT_OWN_DATA)
public final class SetFindable implements Command<Boolean>, RequiresSelf {
    private final long personId;
    private final boolean findable;
    private final LocalDateTime now;

    /**
     * Creates the command.
     *
     * @param personId person who decides.
     * @param findable whether other members may find them.
     * @param now      when.
     */
    public SetFindable(long personId, boolean findable, LocalDateTime now) {
        assert personId > 0 : "person id must be positive: " + personId;
        assert now != null : "the time cannot be null";
        this.personId = personId;
        this.findable = findable;
        this.now = now;
    }

    /** {@inheritDoc} */
    @Override
    public Owner owner() {
        return Owner.fromPersonId(personId);
    }

    /**
     * Saves the decision and records it, unless nothing changes. The bookings already
     * made keep the person: the objection is to being added from now on.
     *
     * @param work operations available during the command.
     * @return whether other members may find the person now.
     * @throws BusinessException if there is no such person.
     */
    @Override
    public Boolean execute(UnitOfWork work) throws BusinessException {
        BusinessChecks.requirePresent(work.forPeople().findById(personId), "There is no person " + personId);
        if (work.forPeople().isFindable(personId) != findable) {
            work.forPeople().setFindable(personId, findable);
            work.forPersonalDataRequests()
                    .save(PersonalDataRequest.done(personId, PersonalDataRight.OBJECT, personId, now));
        }
        return findable;
    }
}
