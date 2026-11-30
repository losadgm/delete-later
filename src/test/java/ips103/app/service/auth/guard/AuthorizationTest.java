package ips103.app.service.auth.guard;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.User;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.auth.session.Principal;
import ips103.app.service.auth.session.Session;
import ips103.app.service.exceptions.AccessDeniedException;
import ips103.app.service.exceptions.AccessDeniedException.Reason;

/**
 * Unit tests of the session checks.
 */
class AuthorizationTest {
    private final Session session = new Session();
    private final Authorization authorization = new Authorization(session);

    @Test
    void rejectsEverythingWithoutASession() {
        assertThrows(AccessDeniedException.class, () -> authorization.requireSelf(Owner.fromEmployeeId(7)));
        assertThrows(AccessDeniedException.class, () -> authorization.requireAny(Permission.OPEN_TICKET));
    }

    @Test
    void acceptsTheSubjectOfTheSession() {
        session.login(Principal.fromEmployee(new User(1, 1, 0, "user", User.Role.OPERATOR), 7));

        assertDoesNotThrow(() -> authorization.requireSelf(Owner.fromEmployeeId(7)));
    }

    @Test
    void rejectsAnotherSubjectEvenForAnAdministrator() {
        session.login(Principal.fromEmployee(new User(1, 1, 0, "user", User.Role.ADMIN), 7));

        assertThrows(AccessDeniedException.class, () -> authorization.requireSelf(Owner.fromEmployeeId(8)));
    }

    @Test
    void checksThePermissionsTheRoleOfTheSessionGrants() throws Exception {
        session.login(Principal.fromEmployee(new User(1, 1, 0, "user", User.Role.OPERATOR), 7));

        authorization.requireAny(Permission.OPEN_TICKET);
        assertTrue(authorization.has(Permission.OPEN_TICKET));
        assertFalse(authorization.has(Permission.CREATE_EMPLOYEE));
        assertThrows(AccessDeniedException.class, () -> authorization.requireAny(Permission.CREATE_EMPLOYEE));
        assertDoesNotThrow(() -> authorization.requireAny(Permission.CREATE_EMPLOYEE, Permission.OPEN_TICKET),
                "any of the permissions is enough");
    }

    @Test
    void resolvesTheEmployeeOfTheSession() throws Exception {
        session.login(Principal.fromEmployee(new User(1, 1, 0, "user", User.Role.OPERATOR), 7));

        assertEquals(Optional.of(7L), session.employeeId());
        assertTrue(session.memberId().isEmpty(), "the employee is not a member");
        assertTrue(new Session().employeeId().isEmpty(), "a session without user holds no employee");
    }

    @Test
    void letsAMemberWorkWithItsOwnDataOnly() {
        session.login(Principal.fromMember(new User(1, 1, 0, "member", User.Role.MEMBER), 7));

        assertDoesNotThrow(() -> authorization.requireSelf(Owner.fromMemberId(7)));
        assertThrows(AccessDeniedException.class, () -> authorization.requireSelf(Owner.fromMemberId(8)));
        assertThrows(AccessDeniedException.class, () -> authorization.requireSelf(Owner.fromEmployeeId(7)),
                "a member is not the employee that happens to have the same id");
    }

    @Test
    void letsAPersonWhoIsBothWorkAsEmployeeAndAsMember() {
        session.login(new Principal(new User(1, 1, 0, "both", User.Role.OPERATOR),
                Set.of(Owner.fromEmployeeId(3), Owner.fromMemberId(9))));

        assertDoesNotThrow(() -> authorization.requireSelf(Owner.fromEmployeeId(3)));
        assertDoesNotThrow(() -> authorization.requireSelf(Owner.fromMemberId(9)));
        assertEquals(Optional.of(9L), session.memberId());
    }

    @Test
    void readsEachKindOfSubjectFromTheSetOfThePerson() {
        Principal both = new Principal(new User(1, 1, 0, "both", User.Role.OPERATOR),
                Set.of(Owner.fromMemberId(9), Owner.fromEmployeeId(3)));
        Principal nobody = new Principal(new User(2, 1, 0, "nobody", User.Role.OPERATOR), Set.of());

        assertEquals(Optional.of(3L), both.employeeId());
        assertEquals(Optional.of(9L), both.memberId());
        assertTrue(nobody.employeeId().isEmpty() && nobody.memberId().isEmpty());
        assertFalse(nobody.owns(Owner.fromEmployeeId(3)), "a person who is no subject owns nothing");
    }

    @Test
    void saysWhyItDenies() {
        assertEquals(Reason.NO_SESSION, assertThrows(AccessDeniedException.class,
                () -> authorization.requireAny(Permission.OPEN_TICKET)).reason());
        assertEquals(Reason.NO_SESSION, assertThrows(AccessDeniedException.class,
                () -> authorization.requireSelf(Owner.fromEmployeeId(7))).reason());

        session.login(Principal.fromEmployee(new User(1, 1, 0, "user", User.Role.OPERATOR), 7));

        assertEquals(Reason.NOT_GRANTED, assertThrows(AccessDeniedException.class,
                () -> authorization.requireAny(Permission.CREATE_EMPLOYEE)).reason());
        assertEquals(Reason.ANOTHER_SUBJECT, assertThrows(AccessDeniedException.class,
                () -> authorization.requireSelf(Owner.fromEmployeeId(8))).reason());
    }

    @Test
    void resolvesThePersonOfTheSession() {
        assertTrue(session.personId().isEmpty(), "a session without user holds no person");

        session.login(Principal.fromMember(new User(1, 1, 5, "member", User.Role.MEMBER), 7));

        assertEquals(Optional.of(5L), session.personId());
    }
}
