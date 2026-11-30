package ips103.app.presentation.swing.pool;

import java.awt.Dimension;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

import javax.swing.JFrame;
import javax.swing.JMenuBar;

import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.swing.core.ViewMenu;
import ips103.app.presentation.utils.i18n.Messages;

/** Pool list window; reloads the latest statuses when activated. */
public final class PoolListView extends JFrame {
    private static final long serialVersionUID = 1L;
    private final PoolListPanel panel;
    private final ViewMenu menu;

    public PoolListView(ViewChain chain, PoolListPanel panel, Runnable refresh) {
        this.panel = panel;
        menu = new ViewMenu(chain);
        var bar = new JMenuBar();
        bar.add(menu);
        setJMenuBar(bar);
        setContentPane(panel);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(960, 580);
        setMinimumSize(new Dimension(780, 400));
        setLocationRelativeTo(chain.current().orElse(null));
        addWindowListener(new WindowAdapter() {
            @Override public void windowActivated(WindowEvent event) { refresh.run(); }
        });
        retranslate();
    }

    public void retranslate() {
        setTitle(Messages.text("pool.list.title"));
        menu.retranslate();
        panel.retranslate();
    }
}
