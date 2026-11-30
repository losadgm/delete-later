package ips103.app.service.exceptions;

import lombok.experimental.StandardException;

/**
 * Unexpected failure of the data layer. It is not a business error and it
 * is not checked: it travels up to the failure barrier.
 *
 * <p>
 * Lombok's {@code @StandardException} generates the usual constructors.
 */
@StandardException
public class UnexpectedException extends RuntimeException {

    private static final long serialVersionUID = 1L;
}
