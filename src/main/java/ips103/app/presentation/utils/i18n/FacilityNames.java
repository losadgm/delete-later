package ips103.app.presentation.utils.i18n;

import java.util.Locale;

/**
 * The name of a facility in the language in use. A facility is stored with one
 * name; the ones the application knows have a text in the bundles, and any other
 * keeps the name it was stored with.
 */
public final class FacilityNames {

    private FacilityNames() {
    }

    /**
     * Translates the name of a facility.
     *
     * @param storedName the name the facility is stored with.
     * @return its text in the language in use, or the stored name when it has none.
     */
    public static String of(String storedName) {
        assert storedName != null : "the name cannot be null";
        return Messages.text(keyOf(storedName), storedName);
    }

    /**
     * The key of the text of a facility: {@code facility.} and its name in camel
     * case, so "Swimming pool" reads {@code facility.swimmingPool}.
     *
     * @param storedName the name the facility is stored with.
     * @return the key of its text.
     */
    public static String keyOf(String storedName) {
        assert storedName != null : "the name cannot be null";
        StringBuilder key = new StringBuilder("facility.");
        boolean upper = false;
        boolean first = true;
        for (char letter : storedName.trim().toCharArray()) {
            if (!Character.isLetterOrDigit(letter)) {
                upper = !first;
                continue;
            }
            String piece = String.valueOf(letter);
            key.append(first ? piece.toLowerCase(Locale.ROOT) : upper ? piece.toUpperCase(Locale.ROOT)
                    : piece.toLowerCase(Locale.ROOT));
            first = false;
            upper = false;
        }
        return key.toString();
    }
}
