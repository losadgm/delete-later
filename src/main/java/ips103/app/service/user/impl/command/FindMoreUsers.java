package ips103.app.service.user.impl.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Member;
import ips103.app.domain.entity.Person;
import ips103.app.domain.entity.User;
import ips103.app.domain.value.EmployeeCriteria;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.Public;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.user.UserService.UserSummary;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that lists the users that follow a cursor, each one with the personal
 * data of the person it belongs to.
 */
@Public
public class FindMoreUsers implements Command<List<UserSummary>> {
    private final EmployeeCriteria criteria;
    private final Optional<User> after;
    private final int size;

    /**
     * Creates the command.
     *
     * @param criteria search and filter of the employees the users belong to.
     * @param after    user already read that this batch follows, empty to start
     *                 at the first one.
     * @param size     maximum number of users to return.
     */
    public FindMoreUsers(EmployeeCriteria criteria, Optional<User> after, int size) {
        assert criteria != null : "the criteria cannot be null";
        assert after != null : "the user to follow cannot be null";
        assert size > 0 : "the size must be positive: " + size;

        this.criteria = criteria;
        this.after = after;
        this.size = size;
    }

    /** {@inheritDoc} */
    @Override
    public List<UserSummary> execute(UnitOfWork work) throws BusinessException {
        List<UserSummary> summaries = new ArrayList<>();
        for (User user : work.forUsers().findMore(criteria, after, size)) {
            Optional<Person> person = work.forEmployees().findByPersonId(user.getPersonId()).map(Employee::person)
                    .or(() -> work.forMembers().findByPersonId(user.getPersonId()).map(Member::person));
            summaries.add(new UserSummary(user, BusinessChecks.requirePresent(person,
                    "User " + user.getId() + " belongs to a person who is neither an employee nor a member")));
        }
        return summaries;
    }
}
