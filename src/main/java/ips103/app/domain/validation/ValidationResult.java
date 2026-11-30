package ips103.app.domain.validation;

import java.util.ArrayList;
import java.util.List;

/**
 * Result of validating a domain object: all the broken rules, without throwing.
 * A presentation can show them all and the service can fail fast with them.
 */
public final class ValidationResult {

    private final List<ValidationError> errors = new ArrayList<>();

    private ValidationResult() {
    }

    /** Creates a result without errors. */
    public static ValidationResult valid() {
        return new ValidationResult();
    }

    /**
     * Records a broken rule.
     *
     * @param property property that is not valid.
     * @param code     stable code of the rule.
     * @return this result, to chain more errors.
     */
    public ValidationResult add(String property, String code) {
        errors.add(new ValidationError(property, code));
        return this;
    }

    /**
     * Adds the errors of another result, prefixing their property with a path.
     *
     * @param other  result whose errors are added.
     * @param prefix path of the property they belong to (e.g.
     *               {@code periods[2]}).
     * @return this result, to chain more errors.
     */
    public ValidationResult addAll(ValidationResult other, String prefix) {
        for (ValidationError error : other.errors)
            add(prefix + "." + error.property(), error.code());
        return this;
    }

    /**
     * Adds the errors of another result, keeping their properties.
     *
     * @param other result whose errors are added.
     * @return this result, to chain more errors.
     */
    public ValidationResult addAll(ValidationResult other) {
        errors.addAll(other.errors);
        return this;
    }

    /**
     * Checks whether the object is valid.
     *
     * @return {@code true} if no rule was broken.
     */
    public boolean isValid() {
        return errors.isEmpty();
    }

    /**
     * Returns the broken rules.
     *
     * @return the errors, as an unmodifiable list.
     */
    public List<ValidationError> errors() {
        return List.copyOf(errors);
    }
}
