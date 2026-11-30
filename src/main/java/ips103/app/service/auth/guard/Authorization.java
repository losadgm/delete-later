package ips103.app.service.auth.guard;

import java.util.Arrays;

import ips103.app.service.auth.owner.Owner;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.auth.permission.RoleGrants;
import ips103.app.service.auth.session.Principal;
import ips103.app.service.auth.session.Session;
import ips103.app.service.exceptions.AccessDeniedException;
import ips103.app.service.exceptions.AccessDeniedException.Reason;

/**
 * Checks what the user of the session may do: the permissions its role grants
 * and the subject it is.
 */
public final class Authorization {
    private final Session session;

    /**
     * Creates the checker over the given session.
     *
     * @param session session that holds the user in use.
     */
    public Authorization(Session session) {
        assert session != null : "the session cannot be null";
        this.session = session;
    }

    /**
     * Returns whether the role of the user of the session grants the permission.
     *
     * @param permission permission to check.
     * @return {@code true} if the session has a user whose role grants it.
     */
    public boolean has(Permission permission) {
        assert permission != null : "the permission cannot be null";
        return session.user().filter(user -> RoleGrants.grants(user.getRole(), permission)).isPresent();
    }

    /**
     * Fails if the role of the user of the session grants none of the
     * permissions.
     *
     * @param permissions permissions that allow the operation, any of them.
     * @throws AccessDeniedException if there is no session or its role grants
     *                               none of them.
     */
    public void requireAny(Permission... permissions) throws AccessDeniedException {
        assert permissions != null && permissions.length > 0 : "at least one permission is required";
        if (session.user().isEmpty())
            throw new AccessDeniedException(Reason.NO_SESSION, "Sign in first");
        if (Arrays.stream(permissions).noneMatch(this::has))
            throw new AccessDeniedException(Reason.NOT_GRANTED, "Permission required: " + Arrays.toString(permissions));
    }

    /**
     * Fails if the session does not hold the subject of the operation.
     *
     * @param owner subject the operation works with.
     * @throws AccessDeniedException if there is no session or it holds another
     *                               subject.
     */
    public void requireSelf(Owner owner) throws AccessDeniedException {
        assert owner != null : "the owner cannot be null";
        Principal principal = session.principal().orElseThrow(() -> new AccessDeniedException(Reason.NO_SESSION, "Sign in first"));
        if (!principal.owns(owner))
            throw new AccessDeniedException(Reason.ANOTHER_SUBJECT, "The signed-in user changed. Reopen the window.");
    }
}
