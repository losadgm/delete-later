package ips103.app.presentation.swing.requests.review;

import java.awt.Dimension;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

import javax.swing.JFrame;
import javax.swing.JMenuBar;

import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.swing.core.ViewMenu;
import ips103.app.presentation.utils.i18n.Messages;

/** Administrator review window; reloads requests and decisions when activated. */
public final class TimeOffReviewView extends JFrame {
    private static final long serialVersionUID = 1L;
    private final ViewMenu menu;
    private final TimeOffReviewPanel panel;

    /** Creates the window and connects activation to the controller's reload action. */
    public TimeOffReviewView(ViewChain chain, TimeOffReviewPanel panel, Runnable reload) {
        this.panel = panel;
        menu = new ViewMenu(chain);
        var bar = new JMenuBar();
        bar.add(menu);
        setJMenuBar(bar);
        setContentPane(panel);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(1050, 620);
        setMinimumSize(new Dimension(900, 400));
        setLocationRelativeTo(chain.current().orElse(null));
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowActivated(WindowEvent event) {
                reload.run();
            }
        });
    }

    /** Applies the language selected in any window of the application. */
    public void retranslate() {
        setTitle(Messages.text("review.title"));
        menu.retranslate();
        panel.retranslate();
    }
}
