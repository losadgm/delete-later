package ips103.app.service;

import ips103.app.persistence.UnitOfWork;
import ips103.app.service.exceptions.BusinessException;

/**
 * Unit of work that runs as a single all-or-nothing operation.
 *
 * <p>
 * It is the centerpiece of the Command pattern: the service defines
 * <em>what</em> has to be done (read, validate, update, audit) and the
 * {@link CommandExecutor} decides <em>how</em> to run it, so that all its
 * changes are applied together or not at all.
 *
 * <p>
 * Being a functional interface, simple commands can be written as lambdas; the
 * complex ones, such as {@code CreateEmployee}, are implemented as named
 * classes.
 *
 * @param <T> type of the result returned by the command
 */
@FunctionalInterface
public interface Command<T> {

	/**
	 * Runs the command with the data operations in progress.
	 *
	 * @param work operations available during the command.
	 * @return the result of the command.
	 * @throws BusinessException if the command breaks a
	 *                           business rule.
	 */
	T execute(UnitOfWork work) throws BusinessException;
}
