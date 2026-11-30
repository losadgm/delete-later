package ips103.app.persistence;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Pass;

/**
 * Access to the multi-use passes of the members.
 */
public interface Passes {

    /**
     * Saves a new pass.
     *
     * @param pass pass to save; its id and version are assigned to it.
     * @return the saved pass.
     */
    Pass save(Pass pass);

    /** All of a member's passes, including exhausted and legacy passes, newest date/ID first. */
    List<Pass> findAllOf(long memberId);

    /**
     * Returns a pass.
     *
     * @param id id of the pass.
     * @return the pass, or {@code Optional.empty()} if there is none.
     */
    Optional<Pass> findById(long id);

    /**
     * Returns the passes of a member that have a use left, oldest first.
     *
     * @param memberId id of the member.
     * @return the passes with uses left.
     */
    List<Pass> findWithUsesOf(long memberId);

    /** Available passes for one facility, oldest purchase date/ID first. */
    List<Pass> findWithUsesOf(long memberId, long facilityId);

    /** Remaining uses that can pay for a booking at the given facility. */
    int usesLeftOf(long memberId, long facilityId);

    /**
     * Returns the passes bought within some days.
     *
     * @param from first day, included.
     * @param to   last day, included.
     * @return the passes, by day bought.
     */
    List<Pass> findPurchasedBetween(LocalDate from, LocalDate to);

    /**
     * Counts the uses a member has left on all their passes.
     *
     * @param memberId id of the member.
     * @return the uses left.
     */
    int usesLeftOf(long memberId);

    /**
     * Saves the uses left of a pass.
     *
     * @param pass pass with its uses left; its new version is assigned to it.
     */
    void update(Pass pass);
}
