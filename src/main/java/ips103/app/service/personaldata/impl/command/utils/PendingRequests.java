package ips103.app.service.personaldata.impl.command.utils;

import java.util.Optional;

import ips103.app.domain.entity.PersonalDataRequest;
import ips103.app.domain.value.PersonalDataRight;
import ips103.app.persistence.UnitOfWork;

/**
 * The requests of a person that still wait for the administrator.
 */
public final class PendingRequests {
    private PendingRequests() {
    }

    /**
     * Finds the request of a kind that still waits for the administrator.
     *
     * @param work     operations available during the command.
     * @param personId person whose data it is about.
     * @param kind     what it asks for.
     * @return the request, or {@code Optional.empty()} if there is none.
     */
    public static Optional<PersonalDataRequest> of(UnitOfWork work, long personId, PersonalDataRight kind) {
        return work.forPersonalDataRequests().findOfPerson(personId).stream()
                .filter(request -> request.isPending() && request.getKind() == kind).findFirst();
    }
}
