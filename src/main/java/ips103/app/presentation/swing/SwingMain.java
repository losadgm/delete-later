package ips103.app.presentation.swing;

import javax.swing.SwingUtilities;

import com.formdev.flatlaf.FlatLightLaf;

import ips103.app.CompositionRoot;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.swing.development.DevelopmentHubController;
import ips103.app.presentation.swing.development.DevelopmentHubView;

/**
 * Entry point of the Swing presentation: opens the development hub.
 */
public class SwingMain {

    /**
     * Starts the application.
     *
     * @param args command-line arguments (not used).
     */
    public static void main(String[] args) {
        FlatLightLaf.setup();
        CompositionRoot root = new CompositionRoot();
        SwingUtilities.invokeLater(() -> show(root));
    }

    private static void show(CompositionRoot root) {
        ViewChain chain = new ViewChain();
        DevelopmentHubView view = new DevelopmentHubView(chain);
        new DevelopmentHubController(chain, root, view);
        chain.attach(view, view::retranslate);
        view.setVisible(true);
    }
}
