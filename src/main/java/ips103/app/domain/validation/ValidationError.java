package ips103.app.domain.validation;

/**
 * A single broken rule: which property failed and the stable code of the rule,
 * used by the presentation to translate it.
 *
 * @param property property of the object that is not valid.
 * @param code     stable code of the rule.
 */
public record ValidationError(String property, String code) {
}
