package ips103.app.presentation.utils.i18n;

import java.text.MessageFormat;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

/**
 * Texts of the application, translated with the bundles of the language in use.
 */
public final class Messages {
    private static final String BUNDLE = "i18n.messages";
    /**
     * A language without texts falls back to the default bundle (English) and not
     * to
     * the language of the system.
     */
    private static final ResourceBundle.Control CONTROL = ResourceBundle.Control
            .getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES);

    private static Locale locale = Locale.ENGLISH;
    private static ResourceBundle bundle = load(locale);

    private Messages() {
    }

    /** @return the language in use. */
    public static Locale locale() {
        return locale;
    }

    /**
     * Changes the language of the application.
     *
     * @param newLocale language to use from now on.
     */
    public static void setLocale(Locale newLocale) {
        assert newLocale != null : "the language cannot be null";
        locale = newLocale;
        bundle = load(locale);
    }

    private static ResourceBundle load(Locale locale) {
        return ResourceBundle.getBundle(BUNDLE, locale, CONTROL);
    }

    /**
     * Returns the text of a key.
     *
     * @param key key of the text.
     * @return the text of the key, or the key itself if it has no text.
     */
    public static String text(String key) {
        return text(key, key);
    }

    /**
     * Returns the text of a key.
     *
     * @param key         key of the text.
     * @param defaultText text to use if the key has no text.
     * @return the text of the key, or the default text if it has none.
     */
    public static String text(String key, String defaultText) {
        try {
            return bundle.getString(key);
        } catch (MissingResourceException error) {
            return defaultText;
        }
    }

    /**
     * Returns the text of a key with its parameters filled in.
     *
     * @param key  key of the text.
     * @param args parameters of the text, in the order of its placeholders.
     * @return the text with the parameters filled in.
     */
    public static String format(String key, Object... args) {
        return MessageFormat.format(bundle.getString(key), args);
    }
}
