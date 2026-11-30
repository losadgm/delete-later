package ips103.app.presentation.swing.dashboard;

import java.awt.Dimension;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JMenuBar;
import javax.swing.KeyStroke;

import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.swing.core.ViewMenu;
import ips103.app.presentation.utils.i18n.Messages;

/** Window of the club dashboard; reads the metrics again whenever it is activated. */
public final class ClubDashboardView extends JFrame {
    private static final long serialVersionUID = 1L;
    private final ViewMenu menu;
    private final ClubDashboardPanel panel;

    /**
     * Creates the window.
     *
     * @param chain  chain of views the window belongs to.
     * @param panel  the dashboard.
     * @param reload what to run whenever the window is activated.
     */
    public ClubDashboardView(ViewChain chain, ClubDashboardPanel panel, Runnable reload) {
        this.panel = panel;
        menu = new ViewMenu(chain);
        JMenuBar bar = new JMenuBar();
        bar.add(menu);
        setJMenuBar(bar);
        setContentPane(panel);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        getRootPane().setDefaultButton(panel.showButton());
        getRootPane().registerKeyboardAction(event -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowActivated(WindowEvent event) {
                reload.run();
            }
        });
        setSize(1200, 820);
        setMinimumSize(new Dimension(960, 600));
        setLocationRelativeTo(chain.current().orElse(null));
        setExtendedState(MAXIMIZED_BOTH);
        retranslate();
    }

    /** Applies the language selected in any window of the application. */
    public void retranslate() {
        setTitle(Messages.text("dashboard.title"));
        menu.retranslate();
        panel.retranslate();
    }
}
