package ips103.app.domain.validation;

/**
 * Validates a Spanish identity document (DNI): eight digits and the letter that
 * the official table assigns to its number.
 */
public final class NifPolicy {
    /** Letters of the official rule, in the order of the rest of the division. */
    private static final String LETTERS = "TRWAGMYFPDXBNJZSQVHLCKE";
    private static final int DIVISOR = 23;
    private static final int DIGITS = 8;
    private static final int LENGTH = DIGITS + 1;

    private NifPolicy() {
    }

    /**
     * Validates a nif.
     *
     * @param nif nif to validate.
     * @return the broken rules, empty if the nif is a valid identity document.
     */
    public static ValidationResult validate(String nif) {
        ValidationResult result = ValidationResult.valid();
        if (nif == null || nif.isBlank())
            result.add("nif", "employee.nif.required");
        else if (!hasValidFormat(nif))
            result.add("nif", "employee.nif.invalid");
        return result;
    }

    private static boolean hasValidFormat(String nif) {
        String document = nif.trim().toUpperCase();
        if (document.length() != LENGTH)
            return false;
        if (!digitsOf(document))
            return false;
        int number = Integer.parseInt(document.substring(0, DIGITS));
        return document.charAt(DIGITS) == LETTERS.charAt(number % DIVISOR);
    }

    private static boolean digitsOf(String document) {
        for (int i = 0; i < DIGITS; i++)
            if (!Character.isDigit(document.charAt(i)))
                return false;
        return true;
    }
}
