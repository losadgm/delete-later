package ips103.app.service.personaldata.impl.command.utils;

import ips103.app.service.auth.session.Session;
import ips103.app.service.exceptions.AccessDeniedException;

/**
 * Who acts on the requests over personal data: the person of the session.
 */
public final class Acting {
    private Acting() {
    }

    /**
     * Returns the person signed in.
     *
     * @param session session in use.
     * @return the id of the person of the session.
     * @throws AccessDeniedException if nobody is signed in.
     */
    public static long personOf(Session session) throws AccessDeniedException {
        return session.personId().orElseThrow(() -> new AccessDeniedException(
                AccessDeniedException.Reason.NO_SESSION, "Nobody is signed in to act on the request"));
    }
}
