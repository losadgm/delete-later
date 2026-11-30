package ips103.app.service.exceptions;

/**
 * Denied access to a use case, with the reason it was denied.
 */
public class AccessDeniedException extends BusinessException {
    private static final long serialVersionUID = 1L;

    /** Why a use case was denied, so the presentation can say it in its language. */
    public enum Reason {
        /** Nobody is signed in. */
        NO_SESSION,
        /** The role of the session does not grant the use case. */
        NOT_GRANTED,
        /** The use case works with another person than the one signed in. */
        ANOTHER_SUBJECT,
        /** The person signed in has nothing to do with the record. */
        NOT_INVOLVED,
        /** The pool is not assigned to the employee's work team. */
        ANOTHER_TEAM,
        /** The use case declares no permission, so nobody may run it. */
        UNDECLARED
    }

    private final Reason reason;

    /**
     * Creates the exception.
     *
     * @param reason  why the use case was denied.
     * @param message what was denied, for the logs and the developers.
     */
    public AccessDeniedException(Reason reason, String message) {
        super(message);
        assert reason != null : "the reason cannot be null";
        this.reason = reason;
    }

    /** @return why the use case was denied. */
    public Reason reason() {
        return reason;
    }
}
