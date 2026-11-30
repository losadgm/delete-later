package ips103.app.presentation.swing;

import javax.swing.JOptionPane;

import ips103.app.presentation.utils.i18n.Messages;

/**
 * Failure barrier of the Swing presentation: reports a technical error and
 * aborts.
 */
public final class CrashDialog {

    private CrashDialog() {
    }

    /**
     * Shows the summary of a fatal error and ends the application.
     *
     * @param error fatal technical error to report.
     */
    public static void show(Throwable error) {
        assert error != null : "the error cannot be null";
        JOptionPane.showMessageDialog(null, summaryOf(error), Messages.text("crash.title"),
                JOptionPane.ERROR_MESSAGE);
        System.exit(1);
    }

    private static String summaryOf(Throwable error) {
        String message = error.getMessage();
        return message == null || message.isBlank() ? error.getClass().getSimpleName()
                : error.getClass().getSimpleName() + ": " + message;
    }
}
