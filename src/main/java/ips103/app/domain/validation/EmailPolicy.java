package ips103.app.domain.validation;

import java.util.regex.Pattern;

/**
 * Validates the shape of an email address.
 */
public final class EmailPolicy {
    private static final Pattern FORMAT = Pattern.compile("[\\w.!#$%&'*+/=?^`{|}~-]+@[\\w-]+(\\.[\\w-]+)+");

    private EmailPolicy() {
    }

    /**
     * Validates an email address.
     *
     * @param email email to validate.
     * @return the broken rules, empty if the email has a valid shape.
     */
    public static ValidationResult validate(String email) {
        ValidationResult result = ValidationResult.valid();
        if (email == null || email.isBlank())
            result.add("email", "employee.email.required");
        else if (!FORMAT.matcher(email).matches())
            result.add("email", "employee.email.invalid");
        return result;
    }
}
