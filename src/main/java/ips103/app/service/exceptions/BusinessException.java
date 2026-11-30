package ips103.app.service.exceptions;

import java.util.Optional;
import java.util.stream.Collectors;

import ips103.app.domain.validation.ValidationResult;
import lombok.experimental.StandardException;

/**
 * Business error (broken rule, missing data...). It is not a technical failure.
 *
 * <p>
 * Lombok's {@code @StandardException} generates the usual constructors (no
 * arguments, message, cause and message+cause).
 */
@StandardException
public class BusinessException extends Exception {

	private static final long serialVersionUID = 1L;

	private ValidationResult validation;

	/**
	 * Creates the exception from a validation result that found broken rules.
	 *
	 * @param validation result with the broken rules, whose properties and codes
	 *                   are joined as the exception message.
	 */
	public BusinessException(ValidationResult validation) {
		super(joinedRules(validation));
		this.validation = validation;
	}

	/**
	 * Returns the broken rules that caused the error.
	 *
	 * @return the validation result, or {@code Optional.empty()} if the exception
	 *         was not created from one.
	 */
	public Optional<ValidationResult> validation() {
		return Optional.ofNullable(validation);
	}

	private static String joinedRules(ValidationResult validation) {
		if (validation == null)
			return null;
		return validation.errors().stream()
				.map(rule -> rule.property() + ": " + rule.code())
				.collect(Collectors.joining("; "));
	}
}
