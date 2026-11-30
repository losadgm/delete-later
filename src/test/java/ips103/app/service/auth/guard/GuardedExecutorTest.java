package ips103.app.service.auth.guard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import ips103.app.domain.entity.User;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.CommandExecutor;
import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.auth.session.Principal;
import ips103.app.service.auth.session.Session;
import ips103.app.service.exceptions.AccessDeniedException;
import ips103.app.service.exceptions.BusinessException;

/**
 * Unit tests of the command guard.
 */
class GuardedExecutorTest {
    private static final CommandExecutor DELEGATE = new CommandExecutor() {
        @Override
        public <T> T execute(Command<T> command) throws BusinessException {
            return command.execute(null);
        }
    };

    private final Session session = new Session();
    private final GuardedExecutor executor = new GuardedExecutor(DELEGATE,
            new Authorization(session));

    @Test
    void runsACommandThatWorksWithTheSubjectOfTheSession() throws Exception {
        session.login(Principal.fromEmployee(new User(1, 1, 0, "user", User.Role.OPERATOR), 7));

        assertEquals("ok", executor.execute(new OwnCommand(7)));
    }

    @Test
    void rejectsACommandThatWorksWithAnotherSubject() {
        session.login(Principal.fromEmployee(new User(1, 1, 0, "user", User.Role.OPERATOR), 7));

        assertThrows(AccessDeniedException.class, () -> executor.execute(new OwnCommand(8)));
    }

    @Test
    void runsACommandWhoseRoleGrantsOneOfItsPermissions() throws Exception {
        session.login(Principal.fromEmployee(new User(1, 1, 0, "user", User.Role.ADMIN), 7));

        assertEquals("ok", executor.execute(new AdminCommand()));
    }

    @Test
    void rejectsACommandWhoseRoleGrantsNoneOfItsPermissions() {
        session.login(Principal.fromEmployee(new User(1, 1, 0, "user", User.Role.OPERATOR), 7));

        assertThrows(AccessDeniedException.class, () -> executor.execute(new AdminCommand()));
    }

    @Test
    void rejectsACommandWithPermissionsWithoutASession() {
        assertThrows(AccessDeniedException.class, () -> executor.execute(new AdminCommand()));
    }

    @RequiresPermission({ Permission.CREATE_EMPLOYEE, Permission.CREATE_WORK_TEAM })
    private static final class AdminCommand implements Command<String> {
        @Override
        public String execute(UnitOfWork work) {
            return "ok";
        }
    }

    @Test
    void deniesACommandThatDeclaresNoPermissionEvenToAnAdministrator() {
        session.login(Principal.fromEmployee(new User(1, 1, 0, "user", User.Role.ADMIN), 7));

        AccessDeniedException denied = assertThrows(AccessDeniedException.class,
                () -> executor.execute(work -> "ok"), "a command that forgot its permission is denied, not allowed");
        assertEquals(AccessDeniedException.Reason.UNDECLARED, denied.reason());
    }

    @Test
    void runsAPublicCommandWithoutASession() throws Exception {
        assertEquals("ok", executor.execute(new PublicCommand()));
    }

    @Public
    private static final class PublicCommand implements Command<String> {
        @Override
        public String execute(UnitOfWork work) {
            return "ok";
        }
    }

    @RequiresPermission(Permission.VIEW_OWN_TIME_OFF)
    private record OwnCommand(long employeeId) implements Command<String>, RequiresSelf {
        @Override
        public Owner owner() {
            return Owner.fromEmployeeId(employeeId);
        }

        @Override
        public String execute(UnitOfWork work) {
            return "ok";
        }
    }
}
