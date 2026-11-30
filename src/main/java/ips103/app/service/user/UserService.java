package ips103.app.service.user;

import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.User;
import ips103.app.domain.value.EmployeeCriteria;
import ips103.app.service.auth.session.Principal;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.domain.entity.Person;

/**
 * Service to list the users of the employees, in growing batches, so one of
 * them can be chosen to start the session.
 *
 * <p>
 * Any operation can also fail with {@link ips103.app.service.exceptions.UnexpectedException} if the data
 * layer fails.
 */
public interface UserService {

    /**
     * Returns the users that follow the given one, employees and members, with the
     * personal data of their person.
     *
     * @param criteria search and filter of the employees the users belong to.
     * @param after    user already read that this batch follows, empty to start
     *                 at the first one.
     * @param size     maximum number of users to return.
     * @return the users found, with the personal data of their person, ordered by
     *         id.
     * @throws BusinessException if the search cannot be run.
     */
    List<UserSummary> findMore(EmployeeCriteria criteria, Optional<User> after, int size) throws BusinessException;

    /**
     * Returns what the person of an account is, an employee, a member or both, to
     * start a session with it.
     *
     * @param user account that starts the session.
     * @return the principal of the account.
     * @throws BusinessException if the role of the account does not match what its
     *                           person is.
     */
    Principal principalOf(User user) throws BusinessException;

    /**
     * A user with the person it belongs to, so the user can be listed by the name
     * and the email of that person.
     *
     * @param user   user of the application.
     * @param person person the user belongs to, an employee, a member or both.
     */
    record UserSummary(User user, Person person) {
    }
}
