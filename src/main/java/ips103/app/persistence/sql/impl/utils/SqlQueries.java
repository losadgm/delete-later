package ips103.app.persistence.sql.impl.utils;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Repository of the SQL statements of the Table Data Gateways
 * ({@code /queries.properties}).
 */
public final class SqlQueries {
	private static final String RESOURCE = "/queries.properties";
	private static final Properties QUERIES = load();

	private SqlQueries() {
	}

	/** Returns the SQL statement for the key; fails fast if it does not exist. */
	public static String get(String key) {
		String sql = QUERIES.getProperty(key);
		if (sql == null)
			throw new IllegalStateException("SQL query not found in " + RESOURCE + ": " + key);
		return sql;
	}

	private static Properties load() {
		Properties queries = new Properties();
		try (InputStream input = SqlQueries.class.getResourceAsStream(RESOURCE)) {
			if (input == null)
				throw new IllegalStateException("Cannot find " + RESOURCE + " in the classpath");
			queries.load(input);
		} catch (IOException e) {
			throw new IllegalStateException("Error reading " + RESOURCE, e);
		}
		return queries;
	}
}
