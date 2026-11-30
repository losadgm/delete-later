package ips103.app.domain.validation.personaldata;

/**
 * What the rules of correcting one's personal data look at.
 *
 * @param name               name asked for.
 * @param surname            surname asked for.
 * @param email              email asked for.
 * @param addressLine1       first line of the address asked for.
 * @param emailTaken         whether someone else on the staff already uses the email.
 * @param nif                NIF asked for.
 * @param currentNif         NIF the person has now.
 * @param nifTaken           whether someone else already has the NIF asked for.
 * @param nifChangeRequested whether a change of NIF already waits for the
 *                           administrator.
 */
public record CorrectionFacts(String name, String surname, String email, String addressLine1, boolean emailTaken,
        String nif, String currentNif, boolean nifTaken, boolean nifChangeRequested) {

    /**
     * Creates the facts of a correction.
     *
     * @param name               name asked for; empty when none.
     * @param surname            surname asked for; empty when none.
     * @param email              email asked for; empty when none.
     * @param addressLine1       first line of the address; empty when none.
     * @param emailTaken         whether someone else on the staff uses the email.
     * @param nif                NIF asked for; empty when none.
     * @param currentNif         NIF the person has now.
     * @param nifTaken           whether someone else has the NIF asked for.
     * @param nifChangeRequested whether a change of NIF already waits.
     */
    public CorrectionFacts {
        assert name != null && surname != null && email != null && addressLine1 != null && nif != null
                && currentNif != null : "the facts cannot be null, but empty";
    }

    /** @return whether the correction asks for another NIF. */
    public boolean changesTheNif() {
        return !nif.equals(currentNif);
    }
}
