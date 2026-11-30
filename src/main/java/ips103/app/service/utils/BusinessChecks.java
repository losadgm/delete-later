package ips103.app.service.utils;

import java.util.List;
import java.util.Optional;

import ips103.app.domain.validation.ValidationResult;
import ips103.app.service.exceptions.BusinessException;

/**
 * Checks that throw a {@link BusinessException} when the condition named by the
 * method does not hold.
 */
public final class BusinessChecks {
    private BusinessChecks() {
    }

    /**
     * Fails when the result holds any broken rule.
     *
     * @param validation result to check.
     * @throws BusinessException if the result has broken rules.
     */
    public static void check(ValidationResult validation) throws BusinessException {
        assert validation != null : "the validation cannot be null";
        if (!validation.isValid())
            throw new BusinessException(validation);
    }

    /**
     * Fails when the condition does not hold.
     *
     * @param condition condition that must hold.
     * @param property  property that is broken.
     * @param code      code of the broken rule.
     * @throws BusinessException if the condition does not hold.
     */
    public static void check(boolean condition, String property, String code) throws BusinessException {
        if (!condition)
            throw new BusinessException(rule(property, code));
    }

    /**
     * Returns the value of an optional, failing when it is empty.
     *
     * @param value   optional to unwrap.
     * @param message message of the error.
     * @param <T>     type of the value.
     * @return the value of the optional.
     * @throws BusinessException if the optional is empty.
     */
    public static <T> T requirePresent(Optional<T> value, String message) throws BusinessException {
        assert value != null : "the optional cannot be null";
        assert message != null && !message.isBlank() : "the message cannot be blank";
        return value.orElseThrow(() -> new BusinessException(message));
    }

    /**
     * Returns the value of an optional, failing when it is empty.
     *
     * @param value    optional to unwrap.
     * @param property property that is broken.
     * @param code     code of the broken rule.
     * @param <T>      type of the value.
     * @return the value of the optional.
     * @throws BusinessException if the optional is empty.
     */
    public static <T> T requirePresent(Optional<T> value, String property, String code)
            throws BusinessException {
        assert value != null : "the optional cannot be null";
        return value.orElseThrow(() -> new BusinessException(rule(property, code)));
    }

    /**
     * Fails when the optional holds a value.
     *
     * @param value   optional to check.
     * @param message message of the error.
     * @throws BusinessException if the optional is present.
     */
    public static void requireEmpty(Optional<?> value, String message) throws BusinessException {
        assert value != null : "the optional cannot be null";
        if (value.isPresent())
            throw new BusinessException(message);
    }

    /**
     * Returns the text, failing when it is null or blank.
     *
     * @param value   text to check.
     * @param message message of the error.
     * @return the text.
     * @throws BusinessException if the text is null or blank.
     */
    public static String requireNotBlank(String value, String message) throws BusinessException {
        if (value == null || value.isBlank())
            throw new BusinessException(message);
        return value;
    }

    /**
     * Fails when the text holds something other than blanks.
     *
     * @param value   text to check.
     * @param message message of the error.
     * @throws BusinessException if the text is not blank.
     */
    public static void requireBlank(String value, String message) throws BusinessException {
        if (value != null && !value.isBlank())
            throw new BusinessException(message);
    }

    /**
     * Returns the object, failing when it is null.
     *
     * @param value   object to check.
     * @param message message of the error.
     * @param <T>     type of the object.
     * @return the object.
     * @throws BusinessException if the object is null.
     */
    public static <T> T requireNotNull(T value, String message) throws BusinessException {
        if (value == null)
            throw new BusinessException(message);
        return value;
    }

    /**
     * Fails when the object is not null.
     *
     * @param value   object to check.
     * @param message message of the error.
     * @throws BusinessException if the object is not null.
     */
    public static void requireNull(Object value, String message) throws BusinessException {
        if (value != null)
            throw new BusinessException(message);
    }

    /**
     * Returns the list, failing when it is null or empty.
     *
     * @param value   list to check.
     * @param message message of the error.
     * @param <T>     type of the elements.
     * @return the list.
     * @throws BusinessException if the list is null or empty.
     */
    public static <T> List<T> requireNotEmpty(List<T> value, String message) throws BusinessException {
        if (value == null || value.isEmpty())
            throw new BusinessException(message);
        return value;
    }

    /**
     * Fails when the list holds any element.
     *
     * @param value   list to check.
     * @param message message of the error.
     * @throws BusinessException if the list is not empty.
     */
    public static void requireEmpty(List<?> value, String message) throws BusinessException {
        if (value != null && !value.isEmpty())
            throw new BusinessException(message);
    }

    private static ValidationResult rule(String property, String code) {
        assert property != null && !property.isBlank() : "the property cannot be blank";
        assert code != null && !code.isBlank() : "the code cannot be blank";
        return ValidationResult.valid().add(property, code);
    }
}
