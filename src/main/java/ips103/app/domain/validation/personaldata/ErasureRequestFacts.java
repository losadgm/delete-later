package ips103.app.domain.validation.personaldata;

/**
 * What the rules of asking for an erasure look at.
 *
 * @param erased           whether the data of the person are already erased.
 * @param alreadyRequested whether an erasure of the person still waits for the
 *                         administrator.
 * @param expected         what confirms the request: the username of the person,
 *                         or their NIF when they have no account.
 * @param typed            what was typed.
 */
public record ErasureRequestFacts(boolean erased, boolean alreadyRequested, String expected, String typed) {
    /**
     * Creates the facts of a request of erasure.
     *
     * @param erased           whether the data of the person are already erased.
     * @param alreadyRequested whether an erasure still waits for the administrator.
     * @param expected         what confirms the request; never blank.
     * @param typed            what was typed; empty when nothing.
     */
    public ErasureRequestFacts {
        assert expected != null && !expected.isBlank() : "what confirms the request cannot be blank";
        assert typed != null : "what was typed cannot be null, but empty";
    }
}
