package ips103.app.persistence;

import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.User;
import ips103.app.domain.value.EmployeeCriteria;

/**
 * Access to the users of the application.
 */
public interface Users {

    /**
     * Returns the accounts that follow the given one, of employees and of members.
     * The text of the criteria is searched in the username and in the personal
     * data of their person; the rest of the criteria is not used by this read.
     *
     * @param criteria search and filter of the employees the users belong to.
     * @param after    user already read that this batch follows, empty to start
     *                 at the first one.
     * @param size     maximum number of users to return.
     * @return the users found, ordered by id; empty when there is none left.
     */
    List<User> findMore(EmployeeCriteria criteria, Optional<User> after, int size);

    /**
     * Finds the account of a person.
     *
     * @param personId person the account belongs to.
     * @return the account, or {@code Optional.empty()} if the person has none.
     */
    Optional<User> findByPersonId(long personId);

    /**
     * Deletes an account: nothing points at it, and the person can no longer sign
     * in with it.
     *
     * @param user account to delete, identified by id and version.
     */
    void delete(User user);
}
