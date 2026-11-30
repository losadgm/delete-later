package ips103.app.service.personaldata.impl.command.utils;

import ips103.app.domain.entity.Person;
import ips103.app.domain.entity.PersonalDataRequest;
import ips103.app.domain.validation.personaldata.NifChangeFacts;
import ips103.app.domain.value.PersonalDataRight;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;

/**
 * What handling a change of NIF reads: the request and whether the NIF is still free.
 */
public final class NifChange {
    private NifChange() {
    }

    /**
     * Reads a request of change of NIF.
     *
     * @param work      operations available during the command.
     * @param requestId id of the request.
     * @return the request.
     * @throws BusinessException if there is no such request of change of NIF.
     */
    public static PersonalDataRequest requestOf(UnitOfWork work, long requestId) throws BusinessException {
        return BusinessChecks.requirePresent(work.forPersonalDataRequests().findById(requestId)
                .filter(found -> found.getKind() == PersonalDataRight.CHANGE_NIF), "request",
                "personaldata.request.notFound");
    }

    /**
     * The facts the rules of applying a change of NIF look at.
     *
     * @param work    operations available during the command.
     * @param request the request.
     * @return the facts.
     */
    public static NifChangeFacts factsFor(UnitOfWork work, PersonalDataRequest request) {
        boolean taken = work.forPeople().findByNif(request.getDetail())
                .filter(other -> other.getId() != request.getPersonId()).isPresent();
        boolean erased = work.forPeople().findById(request.getPersonId()).map(Person::isErased).orElse(true);
        return new NifChangeFacts(request.isPending(), erased, request.getDetail(), taken);
    }
}
