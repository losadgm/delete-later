package ips103.app.service.auth.session;

import java.util.Optional;

import ips103.app.domain.entity.User;

/**
 * Session of the application: the principal who is using it.
 */
public final class Session {
    /** Background UI requests must observe login/logout changes made on the event thread. */
    private volatile Principal principal;

    /** @return the principal of the session, empty when there is none. */
    public Optional<Principal> principal() {
        return Optional.ofNullable(principal);
    }

    /** @return the user of the session, empty when there is none. */
    public Optional<User> user() {
        return principal().map(Principal::user);
    }

    /** @return the person of the session, empty when there is none. */
    public Optional<Long> personId() {
        return principal().map(Principal::getPersonId);
    }

    /**
     * @return the employee the person of the session is, empty when there is none.
     */
    public Optional<Long> employeeId() {
        return principal().flatMap(Principal::employeeId);
    }

    /**
     * @return the member the person of the session is, empty when there is none.
     */
    public Optional<Long> memberId() {
        return principal().flatMap(Principal::memberId);
    }

    /**
     * Starts the session with a principal.
     *
     * @param principal user and subject of the session.
     */
    public void login(Principal principal) {
        assert principal != null : "the principal cannot be null";
        this.principal = principal;
    }

    /** Ends the session. */
    public void logout() {
        principal = null;
    }
}
