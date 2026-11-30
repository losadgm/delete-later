package ips103.app.service.user.impl.command;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Member;
import ips103.app.domain.entity.User.Role;
import ips103.app.domain.entity.User;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.Public;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.session.Principal;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that finds what the person of an account is, an employee, a member or
 * both, to start a session with it. The person always owns what is theirs.
 */
@Public
public class FindPrincipal implements Command<Principal> {
    private final User user;

    /**
     * Creates the command.
     *
     * @param user account that starts the session.
     */
    public FindPrincipal(User user) {
        assert user != null : "the user cannot be null";
        this.user = user;
    }

    /**
     * Reads the employee and the member of the person of the account, and checks
     * that the role of the account matches them.
     *
     * @param work operations available during the command.
     * @return the principal of the account.
     * @throws BusinessException if an operator account belongs to a person who is
     *                           not an employee, or a member account to a person
     *                           who is not a member or is an employee.
     */
    @Override
    public Principal execute(UnitOfWork work) throws BusinessException {
        Optional<Long> employeeId = work.forEmployees().findByPersonId(user.getPersonId()).map(Employee::getId);
        Optional<Long> memberId = work.forMembers().findByPersonId(user.getPersonId()).map(Member::getId);
        if (user.getRole() == Role.MEMBER) {
            BusinessChecks.requirePresent(memberId, "User " + user.getId() + " is a member account of a person"
                    + " who is not a member");
            BusinessChecks.requireEmpty(employeeId, "User " + user.getId() + " is a member account of a person"
                    + " who is an employee");
        } else {
            BusinessChecks.requirePresent(employeeId, "User " + user.getId() + " is an operator account of a"
                    + " person who is not an employee");
        }
        Set<Owner> subjects = new HashSet<>();
        subjects.add(Owner.fromPersonId(user.getPersonId()));
        employeeId.map(Owner::fromEmployeeId).ifPresent(subjects::add);
        memberId.map(Owner::fromMemberId).ifPresent(subjects::add);
        return new Principal(user, subjects);
    }
}
