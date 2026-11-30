package ips103.app.service;

import ips103.app.service.exceptions.BusinessException;

/**
 * Runs a {@link Command} as a single all-or-nothing operation, providing it
 * with its {@link ips103.app.persistence.UnitOfWork}.
 */
public interface CommandExecutor {

	/**
	 * Runs the command and applies its changes if it finishes well.
	 *
	 * @param command command to run.
	 * @return the result of the command.
	 * @throws BusinessException if the command breaks a
	 *                           business rule.
	 */
	<T> T execute(Command<T> command) throws BusinessException;
}
