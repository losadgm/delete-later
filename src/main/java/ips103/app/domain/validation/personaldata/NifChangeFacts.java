package ips103.app.domain.validation.personaldata;

/**
 * What the rules of applying a change of NIF look at.
 *
 * @param pending whether the request still waits for the administrator.
 * @param erased  whether the data of the person were erased meanwhile.
 * @param nif     NIF asked for.
 * @param taken   whether someone else has that NIF by now.
 */
public record NifChangeFacts(boolean pending, boolean erased, String nif, boolean taken) {

    /**
     * Creates the facts of a change of NIF.
     *
     * @param pending whether the request still waits.
     * @param erased  whether the person was erased.
     * @param nif     NIF asked for; never null.
     * @param taken   whether someone else has it.
     */
    public NifChangeFacts {
        assert nif != null : "the NIF cannot be null";
    }
}
