package ips103.app.persistence.sql.impl.utils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.stream.Collectors;

import lombok.SneakyThrows;

import ips103.app.AppProperties;
import ips103.app.persistence.exceptions.PersistenceException;

/**
 * Provider of JDBC connections and of the database creation and load scripts.
 */
public class Database {
	private static final String SCHEMA = "/schema.sql";
	private static final String DATA = "/data.sql";
	private static final String DEMO = "/demos/base.sql";
	private static final String RECEIPT_PAYER = "/migrations/006-receipt-payer.sql";
	private static final String PEOPLE_FINDABLE = "/migrations/008-people-findable.sql";

	private final String url;

	/**
	 * Reads the database configuration from the classpath.
	 *
	 * @throws PersistenceException if the JDBC driver cannot be loaded.
	 */
	public Database() {
		String driver = AppProperties.get("datasource.driver");
		this.url = AppProperties.get("datasource.url");
		try {
			Class.forName(driver);
		} catch (ClassNotFoundException e) {
			throw new PersistenceException("JDBC driver not found: " + driver, e);
		}
	}

	/**
	 * Returns the JDBC url of the database.
	 *
	 * @return the url configured for the database.
	 */
	public String getUrl() {
		return url;
	}

	/**
	 * Opens a connection to the database.
	 *
	 * @return the open connection.
	 * @throws PersistenceException if it cannot connect.
	 */
	public Connection getConnection() {
		try {
			Connection connection = DriverManager.getConnection(url);
			enableForeignKeys(connection);
			return connection;
		} catch (SQLException e) {
			throw new PersistenceException("Cannot connect to " + url, e);
		}
	}

	/** Turns the foreign key checks on for a connection (SQLite has them off). */
	private static void enableForeignKeys(Connection connection) throws SQLException {
		try (Statement statement = connection.createStatement()) {
			statement.execute("PRAGMA foreign_keys = ON");
		}
	}

	/**
	 * Creates the schema (tables) from scratch, ignoring failures in the
	 * {@code drop} statements.
	 *
	 * @throws PersistenceException if the schema cannot be run.
	 */
	public void createDatabase() {
		executeScript(SCHEMA);
	}

	/**
	 * Loads the initial data: what the application needs to work.
	 *
	 * @throws PersistenceException if the data cannot be loaded.
	 */
	public void loadData() {
		executeScript(DATA);
	}

	/**
	 * Loads the base of the demo, the one every scenario starts from: many
	 * employees, members, passes, bookings and tickets, no work team.
	 *
	 * @throws PersistenceException if the data cannot be loaded.
	 */
	public void loadDemo() {
		executeScript(DEMO);
	}

	/**
	 * Runs one more script of the classpath, in its own transaction, such as a
	 * scenario of the demo.
	 *
	 * @param resource path of the script in the classpath, starting with a slash.
	 * @throws PersistenceException if the script cannot be read or run.
	 */
	public void loadScript(String resource) {
		assert resource != null && resource.startsWith("/") : "the script is a path of the classpath: " + resource;
		executeScript(resource);
	}

	/**
	 * Upgrades an existing ticket type constraint, preserving records, references
	 * and the ID sequence. A verified SQLite backup is created next to any file
	 * database before the replacement transaction begins.
	 */
	public void upgradePoolWaterTickets() {
		try (Connection connection = getConnection(); Statement statement = connection.createStatement()) {
			String schema;
			try (var rows = statement.executeQuery("select sql from sqlite_master where type = 'table' and name = 'Tickets'")) {
				schema = rows.next() ? rows.getString(1) : null;
			}
			if (schema == null || schema.contains("'POOL_WATER'"))
				return;
			// Retain any installation-specific indexes and triggers as well as the standard indexes.
			var extraObjects = new java.util.ArrayList<String>();
			try (var objects = statement.executeQuery("select sql from sqlite_master where tbl_name = 'Tickets'"
					+ " and type in ('index', 'trigger') and sql is not null"
					+ " and name not in ('OneOpenTicketPerDay', 'TicketsByAssignee', 'TicketsByAuthor')")) {
				while (objects.next())
					extraObjects.add(objects.getString(1));
			}
			backupBeforeTicketUpgrade(connection);
			// SQLite requires this pragma outside the replacement transaction.
			// It affects only this dedicated connection, which is closed on exit.
			statement.execute("PRAGMA foreign_keys = OFF");
			connection.setAutoCommit(false);
			try {
				for (String raw : read("/migrations/002-pool-water-ticket-type.sql").split(";")) {
					String sql = clean(raw);
					if (!sql.isEmpty())
						statement.executeUpdate(sql);
				}
				for (String sql : extraObjects)
					statement.executeUpdate(sql);
				try (var violations = statement.executeQuery("PRAGMA foreign_key_check")) {
					if (violations.next())
						throw new SQLException("Ticket type upgrade would leave invalid foreign keys");
				}
				connection.commit();
			} catch (SQLException | RuntimeException error) {
				try {
					connection.rollback();
				} catch (SQLException rollbackError) {
					error.addSuppressed(rollbackError);
				}
				throw error;
			}
		} catch (SQLException error) {
			throw new PersistenceException("Cannot upgrade pool-water ticket storage", error);
		}
	}

	/** Adds purchase storage without replacing legacy passes or their references. */
	public void upgradePassPurchases() {
		try (Connection connection = getConnection(); Statement statement = connection.createStatement()) {
			// A database not yet initialized is created later by createDatabase().
			if (!hasTable(connection, "Members") || !hasTable(connection, "Passes"))
				return;
			var pending = new java.util.ArrayList<String>();
			for (String raw : read("/migrations/003-pass-purchases.sql").split(";")) {
				String sql = clean(raw);
				if (sql.isEmpty()) continue;
				if (sql.toLowerCase(java.util.Locale.ROOT).startsWith("alter table")) {
					String[] words = sql.split("\\s+");
					if (!hasColumn(connection, words[2], words[5])) pending.add(sql);
				} else if (!hasTable(connection, "PassPurchases")) {
					pending.add(sql);
				}
			}
			if (pending.isEmpty()) return;
			backupBeforeUpgrade(connection, "pass-purchases");
			connection.setAutoCommit(false);
			try {
				for (String sql : pending) statement.executeUpdate(sql);
				try (var violations = statement.executeQuery("PRAGMA foreign_key_check")) {
					if (violations.next()) throw new SQLException("Pass purchase upgrade would leave invalid foreign keys");
				}
				connection.commit();
			} catch (SQLException | RuntimeException error) {
				try { connection.rollback(); } catch (SQLException rollbackError) { error.addSuppressed(rollbackError); }
				throw error;
			}
		} catch (SQLException error) {
			throw new PersistenceException("Cannot upgrade pass purchase storage", error);
		}
	}

	/** Assigns legacy demo passes a facility, preserving booking references and sequence. */
	public void upgradePassFacilities() {
		try (Connection connection = getConnection(); Statement statement = connection.createStatement()) {
			if (!hasTable(connection, "Passes") || hasColumn(connection, "Passes", "facilityId"))
				return;
			var extraObjects = new java.util.ArrayList<String>();
			try (var objects = statement.executeQuery("select sql from sqlite_master where tbl_name = 'Passes'"
					+ " and type in ('index', 'trigger') and sql is not null")) {
				while (objects.next()) extraObjects.add(objects.getString(1));
			}
			backupBeforeUpgrade(connection, "pass-facilities");
			// Rebuilding a referenced SQLite table requires disabling checks before the transaction.
			statement.execute("PRAGMA foreign_keys = OFF");
			connection.setAutoCommit(false);
			try {
				for (String raw : read("/migrations/004-pass-facilities.sql").split(";")) {
					String sql = clean(raw);
					if (!sql.isEmpty()) statement.executeUpdate(sql);
				}
				for (String sql : extraObjects) statement.executeUpdate(sql);
				try (var violations = statement.executeQuery("PRAGMA foreign_key_check")) {
					if (violations.next()) throw new SQLException("Pass facility upgrade would leave invalid foreign keys");
				}
				connection.commit();
			} catch (SQLException | RuntimeException error) {
				try { connection.rollback(); } catch (SQLException rollbackError) { error.addSuppressed(rollbackError); }
				throw error;
			}
		} catch (SQLException error) {
			throw new PersistenceException("Cannot upgrade pass facility storage", error);
		}
	}

	/** Preserves enrollment episodes and adds durable FIFO waiting lists. */
	public void upgradeCourseEnrollments() {
		try (Connection connection = getConnection(); Statement statement = connection.createStatement()) {
			if (!hasTable(connection, "Enrollments")) return;
			if (hasColumn(connection, "Enrollments", "cancelledOn")) {
				if (!hasTable(connection, "CourseWaitingList"))
					throw new PersistenceException("Incomplete course enrollment schema: waiting list is missing");
				return;
			}
			var extraObjects = new java.util.ArrayList<String>();
			try (var objects = statement.executeQuery("select sql from sqlite_master where tbl_name='Enrollments'"
					+ " and type in ('index','trigger') and sql is not null and name <> 'EnrollmentsByCourse'")) {
				while (objects.next()) extraObjects.add(objects.getString(1));
			}
			backupBeforeUpgrade(connection, "course-enrollments");
			statement.execute("PRAGMA foreign_keys = OFF");
			connection.setAutoCommit(false);
			try {
				for (String raw : read("/migrations/005-course-enrollments.sql").split(";")) {
					String sql = clean(raw);
					if (!sql.isEmpty()) statement.executeUpdate(sql);
				}
				for (String sql : extraObjects) statement.executeUpdate(sql);
				try (var violations = statement.executeQuery("PRAGMA foreign_key_check")) {
					if (violations.next()) throw new SQLException("Course enrollment upgrade would leave invalid foreign keys");
				}
				connection.commit();
			} catch (SQLException | RuntimeException error) {
				try { connection.rollback(); } catch (SQLException rollbackError) { error.addSuppressed(rollbackError); }
				throw error;
			}
		} catch (SQLException error) {
			throw new PersistenceException("Cannot upgrade course enrollment storage", error);
		}
	}

	/**
	 * Keeps on each receipt of a database made before receipts kept their payer the
	 * name and NIF its member has now; a database that already keeps them, or has no
	 * receipts yet, is left as it is.
	 *
	 * @throws PersistenceException if the database cannot be read or upgraded.
	 */
	public void upgradeReceiptPayer() {
		boolean pending;
		try (Connection connection = getConnection()) {
			pending = hasTable(connection, "Receipts") && !hasColumn(connection, "Receipts", "memberName");
		} catch (SQLException error) {
			throw new PersistenceException("Cannot read the receipts of " + url, error);
		}
		if (pending)
			executeScript(RECEIPT_PAYER);
	}

	/**
	 * Lets the people of a database made before anyone could object to being found
	 * be found, as they were; a database that already says it is left as it is.
	 *
	 * @throws PersistenceException if the database cannot be read or upgraded.
	 */
	@SneakyThrows
	public void upgradePeopleFindable() {
		boolean pending;
		try (Connection connection = getConnection()) {
			pending = hasTable(connection, "People") && !hasColumn(connection, "People", "findable");
		}
		if (pending)
			executeScript(PEOPLE_FINDABLE);
	}

	private static boolean hasTable(Connection connection, String table) throws SQLException {
		try (var query = connection.prepareStatement("select 1 from sqlite_master where type = 'table' and name = ?")) {
			query.setString(1, table);
			try (var rows = query.executeQuery()) { return rows.next(); }
		}
	}

	private static boolean hasColumn(Connection connection, String table, String column) throws SQLException {
		try (var query = connection.prepareStatement("select name from pragma_table_info(?) where name = ?")) {
			query.setString(1, table);
			query.setString(2, column);
			try (var rows = query.executeQuery()) { return rows.next(); }
		}
	}

	/** SQLite creates a consistent backup without removing or overwriting any file. */
	private void backupBeforeTicketUpgrade(Connection connection) throws SQLException {
		backupBeforeUpgrade(connection, "pool-water");
	}

	private void backupBeforeUpgrade(Connection connection, String feature) throws SQLException {
		String databaseFile = null;
		try (Statement statement = connection.createStatement();
				var databases = statement.executeQuery("PRAGMA database_list")) {
			while (databases.next())
				if ("main".equals(databases.getString("name")))
					databaseFile = databases.getString("file");
		}
		// In-memory databases have no persistent file to replace or back up.
		if (databaseFile == null || databaseFile.isBlank())
			return;
		var original = java.nio.file.Path.of(databaseFile);
		var backup = original.resolveSibling(original.getFileName()
				+ ".before-" + feature + "-" + java.util.UUID.randomUUID() + ".db");
		try (var statement = connection.prepareStatement("VACUUM main INTO ?")) {
			statement.setString(1, backup.toString());
			statement.execute();
		}
		try (Connection saved = DriverManager.getConnection("jdbc:sqlite:" + backup);
				Statement statement = saved.createStatement();
				var check = statement.executeQuery("PRAGMA integrity_check")) {
			if (!check.next() || !"ok".equals(check.getString(1)))
				throw new SQLException("Schema upgrade backup failed its integrity check");
		}
	}

	/**
	 * Runs the statements of a SQL script of the classpath, all of them in one
	 * transaction: a script that fails halfway leaves the database as it was,
	 * because the connection is closed with the transaction still open.
	 *
	 * @param resource path of the script in the classpath.
	 * @throws PersistenceException if the script cannot be read or run.
	 */
	private void executeScript(String resource) {
		String script = read(resource);
		try (Connection connection = getConnection(); Statement statement = connection.createStatement()) {
			connection.setAutoCommit(false);
			for (String rawStatement : script.split(";"))
				executeStatement(statement, rawStatement);
			connection.commit();
		} catch (SQLException e) {
			throw new PersistenceException("Error running the script " + resource, e);
		}
	}

	/**
	 * Runs a single statement, ignoring the failures of the {@code drop} ones.
	 *
	 * @param statement    statement used to run the SQL.
	 * @param rawStatement raw text of the statement.
	 * @throws SQLException if the statement cannot be run.
	 */
	private void executeStatement(Statement statement, String rawStatement) throws SQLException {
		String sql = clean(rawStatement);
		if (sql.isEmpty())
			return;
		if (sql.toLowerCase().startsWith("drop")) {
			try {
				statement.executeUpdate(sql);
			} catch (SQLException ignored) {
				// the table did not exist yet: this is the normal case the first time
			}
		} else {
			statement.executeUpdate(sql);
		}
	}

	/** Removes blank lines and line comments ({@code --}) and joins the rest. */
	private String clean(String rawStatement) {
		return Arrays.stream(rawStatement.split("\n"))
				.map(String::trim)
				.filter(line -> !line.isEmpty() && !line.startsWith("--"))
				.collect(Collectors.joining(" "));
	}

	/**
	 * Reads a resource of the classpath as UTF-8 text.
	 *
	 * @param resource path of the resource in the classpath.
	 * @return the content of the resource.
	 * @throws PersistenceException if the resource is missing or cannot be read.
	 */
	private String read(String resource) {
		try (InputStream input = Database.class.getResourceAsStream(resource)) {
			if (input == null)
				throw new PersistenceException("Cannot find the script " + resource + " in the classpath");
			return new String(input.readAllBytes(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new PersistenceException("Error reading the script " + resource, e);
		}
	}
}
