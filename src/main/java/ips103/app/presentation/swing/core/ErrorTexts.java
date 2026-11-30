package ips103.app.presentation.swing.core;

import java.util.Optional;
import java.util.stream.Collectors;

import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.exceptions.AccessDeniedException;
import ips103.app.service.exceptions.BusinessException;

/**
 * The text a person reads for a business error, in the language in use.
 */
public final class ErrorTexts {

    private ErrorTexts() {
    }

    /**
     * Returns the text of a business error: why it was denied, the rules it
     * broke, or else its message.
     *
     * @param error error of a use case.
     * @return the text to show.
     */
    public static String of(BusinessException error) {
        assert error != null : "the error cannot be null";
        if (error instanceof AccessDeniedException denied)
            return denied(denied);
        return error.validation()
                .map(validation -> validation.errors().stream()
                        .map(rule -> Messages.text("validation." + rule.code()))
                        .collect(Collectors.joining("\n")))
                .orElseGet(() -> Optional.ofNullable(error.getMessage()).orElse(""));
    }

    /**
     * Returns why a use case was denied.
     *
     * @param denied the denial.
     * @return the text to show.
     */
    public static String denied(AccessDeniedException denied) {
        assert denied != null : "the denial cannot be null";
        return Messages.text("denied." + denied.reason().name());
    }
}
