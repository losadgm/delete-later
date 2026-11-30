package ips103.app.service.personaldata.impl.command;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import ips103.app.domain.entity.Person;
import ips103.app.domain.entity.PersonalDataRequest;
import ips103.app.domain.entity.User;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.personaldata.PersonalDataRequestService.LoggedRequest;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that lists every request over personal data, for the administrator.
 */
@RequiresPermission(Permission.MANAGE_PERSONAL_DATA)
public final class ListRequestHistory implements Command<List<LoggedRequest>> {

    /**
     * Reads every request and who it is about.
     *
     * @param work operations available during the command.
     * @return the requests, the latest first.
     * @throws BusinessException if the person of a request no longer exists.
     */
    @Override
    public List<LoggedRequest> execute(UnitOfWork work) throws BusinessException {
        // A person who asked many times is read once.
        Map<Long, Person> people = new HashMap<>();
        Map<Long, Optional<String>> usernames = new HashMap<>();
        List<LoggedRequest> history = new ArrayList<>();
        for (PersonalDataRequest request : work.forPersonalDataRequests().findAll()) {
            long personId = request.getPersonId();
            if (!people.containsKey(personId)) {
                people.put(personId, BusinessChecks.requirePresent(work.forPeople().findById(personId),
                        "There is no person " + personId));
                usernames.put(personId, work.forUsers().findByPersonId(personId).map(User::getUsername));
            }
            history.add(new LoggedRequest(request, people.get(personId), usernames.get(personId)));
        }
        return history;
    }
}
