package ips103.app;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Application configuration, read from {@code /application.properties}.
 */
public final class AppProperties {
    private static final String RESOURCE = "/application.properties";
    private static final Properties PROPERTIES = load();

    private AppProperties() {
    }

    /** Returns the value of a property; fails fast if it does not exist. */
    public static String get(String key) {
        String value = PROPERTIES.getProperty(key);
        if (value == null)
            throw new IllegalStateException("Property not found in " + RESOURCE + ": " + key);
        return value;
    }

    /** Returns the integer value of a property; fails fast if it is not one. */
    public static int getInt(String key) {
        try {
            return Integer.parseInt(get(key).trim());
        } catch (NumberFormatException e) {
            throw new IllegalStateException("Property is not an integer in " + RESOURCE + ": " + key, e);
        }
    }

    private static Properties load() {
        Properties properties = new Properties();
        try (InputStream input = AppProperties.class.getResourceAsStream(RESOURCE)) {
            if (input == null)
                throw new IllegalStateException("Cannot find " + RESOURCE + " in the classpath");
            properties.load(input);
        } catch (IOException e) {
            throw new IllegalStateException("Error reading " + RESOURCE, e);
        }
        return properties;
    }
}
