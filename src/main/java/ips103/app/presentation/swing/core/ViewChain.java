package ips103.app.presentation.swing.core;

import java.awt.Window;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import ips103.app.presentation.utils.i18n.Messages;

/**
 * Chain of views of the application: the main window, the windows born from it
 * and so on. A window is attached while it is open and forgotten when it is
 * closed, so a change of a global property of the views, like the language,
 * reaches every open window at once.
 *
 * <p>
 * A window that is born from another one takes it as its owner (see
 * {@link #current()}) and is modal, so it blocks its parent while it is open.
 */
public final class ViewChain {
    private final List<OpenView> openViews = new ArrayList<>();

    /**
     * Adds a window to the chain while it is open: it is retranslated with the
     * others and forgotten when it is closed.
     *
     * @param window      window to attach.
     * @param retranslate action that applies the language to the window.
     */
    public void attach(Window window, Runnable retranslate) {
        assert window != null : "the window cannot be null";
        assert retranslate != null : "the action cannot be null";

        openViews.add(new OpenView(window, retranslate));
        window.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent event) {
                openViews.removeIf(view -> view.window() == window);
            }
        });
        retranslate.run();
    }

    /**
     * Changes the language in use and applies it to every open window at once.
     *
     * @param locale language to use from now on.
     */
    public void setLocale(Locale locale) {
        assert locale != null : "the language cannot be null";
        Messages.setLocale(locale);
        openViews.forEach(view -> view.retranslate().run());
    }

    /** @return the window on top of the chain, empty when there is none. */
    public Optional<Window> current() {
        return openViews.isEmpty() ? Optional.empty()
                : Optional.of(openViews.get(openViews.size() - 1).window());
    }

    private record OpenView(Window window, Runnable retranslate) {
    }
}
