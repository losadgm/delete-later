package ips103.app.persistence.exceptions;

import ips103.app.service.exceptions.UnexpectedException;
import lombok.experimental.StandardException;

/**
 * Persistence layer failure (connection, SQL, invariants), a kind of
 * {@link UnexpectedException}.
 *
 * <p>
 * Lombok's {@code @StandardException} generates the usual constructors.
 */
@StandardException
public class PersistenceException extends UnexpectedException {

	private static final long serialVersionUID = 1L;
}
