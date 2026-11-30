package ips103.app.presentation.swing.pass;

import ips103.app.presentation.utils.i18n.Messages;
import java.awt.Dimension;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import javax.swing.*;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.swing.core.ViewMenu;

/** Window shell. Content and behavior are independently testable without a display. */
public final class PassesView extends JFrame {
    private static final long serialVersionUID = 1L;
    private final PassesPanel panel;
    private final ViewMenu menu;
    public PassesView(ViewChain chain, PassesPanel panel, PassesController controller) {
        this.panel = panel;
        menu = new ViewMenu(chain);
        var bar = new JMenuBar(); bar.add(menu); setJMenuBar(bar);
        var scroll = new JScrollPane(panel);
        scroll.getVerticalScrollBar().setUnitIncrement(20);
        setContentPane(scroll);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowActivated(WindowEvent event) { controller.checkSession(); }
            @Override public void windowClosed(WindowEvent event) { controller.close(); }
        });
        getRootPane().registerKeyboardAction(event -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        retranslate();
        setMinimumSize(new Dimension(800, 650));
        setSize(1000, 850);
        setLocationRelativeTo(chain.current().orElse(null));
    }
    public void retranslate() {
        setTitle(Messages.text("passes.title"));
        menu.retranslate(); panel.retranslate();
    }
}
