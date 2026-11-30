package ips103.app.service.personaldata;

import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Person;
import ips103.app.domain.entity.PersonalDataRequest;
import ips103.app.service.exceptions.BusinessException;

/**
 * Use cases of the administrator over the requests people make about their data.
 */
public interface PersonalDataRequestService {
    /**
     * Returns the requests that wait for the administrator.
     *
     * @return the requests, the oldest first, empty if there are none.
     * @throws BusinessException if the session may not handle them.
     */
    List<PendingRequest> pending() throws BusinessException;

    /**
     * Returns every request people made over their data, and every right exercised
     * at once, to show how each was handled.
     *
     * @return the requests, the latest first, empty if there are none.
     * @throws BusinessException if the session may not consult them.
     */
    List<LoggedRequest> history() throws BusinessException;

    /**
     * Records that a person asked for their data to be erased, on their behalf.
     *
     * @param nif NIF of the person.
     * @return the request, pending.
     * @throws BusinessException if nobody has that NIF, their data are already erased
     *                           or asked to be, or the session may not record it.
     */
    PersonalDataRequest registerErasure(String nif) throws BusinessException;

    /**
     * Packs everything the club holds about a person, for the administrator to hand
     * over on their behalf, and records that it was done.
     *
     * @param nif NIF of the person.
     * @return a ZIP with one CSV file per block of data.
     * @throws BusinessException if nobody has that NIF or the session may not do it.
     */
    byte[] exportFor(String nif) throws BusinessException;

    /**
     * Carries out an erasure: the person leaves what is still to come, their account
     * is deleted and their data are blanked, while the history of others and the
     * receipts the law keeps stay whole.
     *
     * @param requestId request of erasure.
     * @throws BusinessException if there is no such request, it is no longer
     *                           pending, the person still works at the club, or the
     *                           session may not carry it out.
     */
    void carryOutErasure(long requestId) throws BusinessException;

    /**
     * Gives a person the NIF they asked for.
     *
     * @param requestId request of change of NIF.
     * @throws BusinessException if there is no such request, it is no longer
     *                           pending, someone took the NIF meanwhile, or the
     *                           session may not apply it.
     */
    void applyNifChange(long requestId) throws BusinessException;

    /**
     * Turns down a change of NIF, leaving the NIF as it was.
     *
     * @param requestId request of change of NIF.
     * @throws BusinessException if there is no such request, it is no longer
     *                           pending, or the session may not turn it down.
     */
    void rejectNifChange(long requestId) throws BusinessException;

    /**
     * A request waiting for the administrator, with who asked for it.
     *
     * @param request        the request.
     * @param person         the person whose data it is about.
     * @param username       the account of the person, if any.
     * @param cannotCarryOut codes of the rules that keep it from being carried out
     *                       now, empty when it can.
     */
    record PendingRequest(PersonalDataRequest request, Person person, Optional<String> username,
            List<String> cannotCarryOut) {
    }

    /**
     * A request as the history keeps it, with who it is about.
     *
     * @param request  the request.
     * @param person   the person whose data it is about, blank once erased.
     * @param username the account of the person, if they still have one.
     */
    record LoggedRequest(PersonalDataRequest request, Person person, Optional<String> username) {
    }
}
