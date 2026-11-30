package ips103.app.persistence;

import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.PersonalDataRequest;

/**
 * Contract of the log of the rights exercised over personal data.
 */
public interface PersonalDataRequests {

    /**
     * Records a right exercised.
     *
     * @param request the right exercised; the generated id and version are
     *                assigned to it.
     * @return the same request, saved.
     */
    PersonalDataRequest save(PersonalDataRequest request);

    /**
     * Saves how a request was resolved.
     *
     * @param request the request as it was read, resolved, identified by id and
     *                version; the new version is assigned to it.
     * @return the same request, saved.
     */
    PersonalDataRequest update(PersonalDataRequest request);

    /**
     * Finds a request.
     *
     * @param id id of the request.
     * @return the request, or {@code Optional.empty()} if there is none with that id.
     */
    Optional<PersonalDataRequest> findById(long id);

    /**
     * Finds the requests waiting for the administrator.
     *
     * @return the requests, the oldest first, empty if there are none.
     */
    List<PersonalDataRequest> findPending();

    /**
     * Finds every request, whoever it is about and wherever it stands.
     *
     * @return the requests, the latest first, empty if there are none.
     */
    List<PersonalDataRequest> findAll();

    /**
     * Finds the rights exercised over the data of a person.
     *
     * @param personId person whose data they were exercised over.
     * @return the requests, the latest first, empty if there are none.
     */
    List<PersonalDataRequest> findOfPerson(long personId);
}
