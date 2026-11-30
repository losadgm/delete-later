package ips103.app.presentation.swing.core;

import java.awt.Component;

import javax.swing.JOptionPane;

import ips103.app.CompositionRoot;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.AccessDeniedException;

/**
 * Asks, before a window opens, whether the session may use it, and says why
 * not in a dialog, so no window opens that the session cannot use.
 */
public final class AccessGate {

    private AccessGate() {
    }

    /**
     * Returns whether the session holds any of the permissions a window needs,
     * showing why not when it does not.
     *
     * @param parent      window the dialog is shown over.
     * @param root        composition root of the application.
     * @param titleKey    key of the title of the window that would open.
     * @param permissions permissions that let the window open, any of them.
     * @return {@code true} if the window may open.
     */
    public static boolean allows(Component parent, CompositionRoot root, String titleKey,
            Permission... permissions) {
        assert parent != null : "the parent cannot be null";
        assert root != null : "the root cannot be null";
        try {
            root.authorization.requireAny(permissions);
            return true;
        } catch (AccessDeniedException denied) {
            JOptionPane.showMessageDialog(parent, ErrorTexts.denied(denied), Messages.text(titleKey),
                    JOptionPane.WARNING_MESSAGE);
            return false;
        }
    }

    /**
     * Returns the window the dialog of a denial goes over: the one on top of the
     * chain or, if there is none, the window that was about to open.
     *
     * @param chain    chain of the windows of the application.
     * @param fallback window that was about to open.
     * @return the window to show the dialog over.
     */
    public static Component parentOf(ViewChain chain, Component fallback) {
        assert chain != null : "the chain cannot be null";
        return chain.current().map(Component.class::cast).orElse(fallback);
    }
}
