package ips103.app.service.auth.session;

import java.util.Optional;
import java.util.Set;

import lombok.Value;
import lombok.experimental.Accessors;

import ips103.app.domain.entity.User;
import ips103.app.service.auth.owner.EmployeeOwner;
import ips103.app.service.auth.owner.MemberOwner;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.owner.PersonOwner;

/**
 * Signed-in person: its account, and the subjects it is, such as the employee
 * and the member. A person who is both signs in once and is both in the
 * session.
 */
@Value
@Accessors(fluent = true)
public class Principal {
    User user;

    /** Subjects the person is, at most one of each kind. */
    Set<Owner> subjects;

    /**
     * Creates the principal of a user.
     *
     * @param user     user of the session.
     * @param subjects subjects its person is, at most one of each kind; empty if
     *                 it is none.
     */
    public Principal(User user, Set<Owner> subjects) {
        assert user != null : "the user cannot be null";
        assert subjects != null : "the subjects cannot be null, but empty";
        assert subjects.stream().map(Object::getClass).distinct().count() == subjects.size()
                : "a person is at most one subject of each kind: " + subjects;
        assert subjects.stream().filter(PersonOwner.class::isInstance)
                .allMatch(person -> person.id() == user.getPersonId())
                : "the person owned is the person of the account: " + subjects;
        this.user = user;
        this.subjects = Set.copyOf(subjects);
    }

    /**
     * Creates the principal of a person who is an employee and nothing else.
     *
     * @param user       user of the session.
     * @param employeeId id of its employee.
     * @return the principal.
     */
    public static Principal fromEmployee(User user, long employeeId) {
        return new Principal(user, Set.of(Owner.fromEmployeeId(employeeId)));
    }

    /**
     * Creates the principal of a person who is a member and nothing else.
     *
     * @param user     user of the session.
     * @param memberId id of its member.
     * @return the principal.
     */
    public static Principal fromMember(User user, long memberId) {
        return new Principal(user, Set.of(Owner.fromMemberId(memberId)));
    }

    /**
     * Returns the person who signed in, the owner of the account.
     *
     * @return the id of the person.
     */
    public long getPersonId() {
        return user.getPersonId();
    }

    /** @return the employee the person is, empty when it is not an employee. */
    public Optional<Long> employeeId() {
        return idOf(EmployeeOwner.class);
    }

    /** @return the member the person is, empty when it is not a member. */
    public Optional<Long> memberId() {
        return idOf(MemberOwner.class);
    }

    /**
     * Returns whether the signed-in person is the subject of an operation.
     *
     * @param owner subject the operation works with.
     * @return {@code true} if the person is that subject.
     */
    public boolean owns(Owner owner) {
        assert owner != null : "the owner cannot be null";
        return subjects.contains(owner);
    }

    private Optional<Long> idOf(Class<? extends Owner> kind) {
        return subjects.stream().filter(kind::isInstance).map(Owner::id).findFirst();
    }
}
