package ips103.app.presentation.utils.i18n;

/**
 * The name of a person as the windows write it. A person whose data were erased
 * keeps no name, and is written as a deleted person in the language in use.
 */
public final class PersonNames {

    private PersonNames() {
    }

    /**
     * Writes the name of a person.
     *
     * @param name    their name, empty once erased.
     * @param surname their surname, empty once erased.
     * @return the name and the surname, or the text of a deleted person.
     */
    public static String of(String name, String surname) {
        assert name != null && surname != null : "the name and the surname cannot be null, but empty";
        return erased(name, surname) ? Messages.text("person.erased") : (name + " " + surname).trim();
    }

    /**
     * Tells whether a name is the one an erased person keeps.
     *
     * @param name    their name.
     * @param surname their surname.
     * @return {@code true} if neither says anything.
     */
    public static boolean erased(String name, String surname) {
        return name.isBlank() && surname.isBlank();
    }
}
