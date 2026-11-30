package ips103.app.persistence.sql.impl;

import java.sql.Connection;
import java.sql.SQLException;

import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.sql.impl.utils.Database;
import ips103.app.service.Command;
import ips103.app.service.CommandExecutor;
import ips103.app.service.WriteCommand;
import ips103.app.service.exceptions.BusinessException;

/**
 * Runs a {@link Command} inside a JDBC transaction.
 *
 * <p>
 * Opens a connection and commits when the command succeeds, rolling back on
 * failure. A {@link WriteCommand} uses explicit SQLite BEGIN IMMEDIATE before
 * its first read; other commands use the existing JDBC deferred transaction.
 */
public class SqlCommandExecutor implements CommandExecutor {
	private final Database database;

	/**
	 * Creates the executor with the database that provides the connections.
	 *
	 * @param database database that opens the connections.
	 */
	public SqlCommandExecutor(Database database) {
		this.database = database;
	}

	/**
	 * Runs the command and commits the transaction if it finishes well.
	 *
	 * @param command command to run.
	 * @return the result of the command.
	 * @throws BusinessException    if the command breaks a business rule.
	 * @throws PersistenceException if the connection or the transaction fails.
	 */
	public <T> T execute(Command<T> command) throws BusinessException {
		try (Connection connection = database.getConnection()) {
			if (command instanceof WriteCommand<?>)
				return executeWrite(connection, command);
			connection.setAutoCommit(false);
			try {
				T result = command.execute(new SqlUnitOfWork(connection));
				connection.commit();
				return result;
			} catch (BusinessException e) {
				rollback(connection, e);
				throw e;
			} catch (RuntimeException e) {
				rollback(connection, e);
				throw e;
			} catch (SQLException e) {
				rollback(connection, e);
				throw new PersistenceException("Error committing the transaction", e);
			}
		} catch (SQLException e) {
			throw new PersistenceException("Connection or transaction error", e);
		}
	}

	/**
	 * Reserve SQLite's sole writer before reading availability or queue state.
	 * Contending writers wait at most five seconds, then fail through the technical
	 * error path without executing the command. No command is silently replayed.
	 * Explicit SQL transaction control keeps BEGIN IMMEDIATE and COMMIT paired;
	 * JDBC autocommit remains enabled so it does not start a deferred transaction.
	 */
	private <T> T executeWrite(Connection connection, Command<T> command) throws SQLException, BusinessException {
		try (var transaction = connection.createStatement()) {
			transaction.execute("PRAGMA busy_timeout = 5000");
			transaction.execute("BEGIN IMMEDIATE");
			try {
				T result = command.execute(new SqlUnitOfWork(connection));
				transaction.execute("COMMIT");
				return result;
			} catch (BusinessException | RuntimeException | SQLException | Error failure) {
				try {
					transaction.execute("ROLLBACK");
				} catch (SQLException rollbackError) {
					failure.addSuppressed(rollbackError);
				}
				throw failure;
			}
		}
	}

	/** Undoes the transaction in progress. */
	private void rollback(Connection connection, Exception cause) {
		try {
			connection.rollback();
		} catch (SQLException rollbackError) {
			cause.addSuppressed(rollbackError);
		}
	}
}
