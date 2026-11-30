package ips103.app.service.personaldata.impl.command;

import java.util.ArrayList;
import java.util.List;

import ips103.app.domain.entity.Person;
import ips103.app.domain.entity.PersonalDataRequest;
import ips103.app.domain.entity.User;
import ips103.app.domain.validation.personaldata.CorrectionPolicy;
import ips103.app.domain.validation.personaldata.ErasurePolicy;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.personaldata.PersonalDataRequestService.PendingRequest;
import ips103.app.service.personaldata.impl.command.utils.Erasure;
import ips103.app.service.personaldata.impl.command.utils.NifChange;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that lists the requests over personal data waiting for the administrator.
 */
@RequiresPermission(Permission.MANAGE_PERSONAL_DATA)
public final class ListPendingRequests implements Command<List<PendingRequest>> {

    /**
     * Reads the pending requests, who they are about and what keeps each from being
     * carried out now.
     *
     * @param work operations available during the command.
     * @return the requests, the oldest first.
     * @throws BusinessException if the person of a request no longer exists.
     */
    @Override
    public List<PendingRequest> execute(UnitOfWork work) throws BusinessException {
        List<PendingRequest> pending = new ArrayList<>();
        for (PersonalDataRequest request : work.forPersonalDataRequests().findPending()) {
            Person person = BusinessChecks.requirePresent(work.forPeople().findById(request.getPersonId()),
                    "There is no person " + request.getPersonId());
            pending.add(new PendingRequest(request, person,
                    work.forUsers().findByPersonId(person.getId()).map(User::getUsername),
                    cannotCarryOut(work, request)));
        }
        return pending;
    }

    /** The rules of each kind of request, asked as carrying it out would. */
    private static List<String> cannotCarryOut(UnitOfWork work, PersonalDataRequest request)
            throws BusinessException {
        return switch (request.getKind()) {
            case ERASE -> ErasurePolicy.TO_CARRY_OUT.codes(Erasure.of(work, request.getPersonId()).factsFor(request));
            case CHANGE_NIF -> CorrectionPolicy.TO_APPLY.codes(NifChange.factsFor(work, request));
            default -> List.of();
        };
    }
}
