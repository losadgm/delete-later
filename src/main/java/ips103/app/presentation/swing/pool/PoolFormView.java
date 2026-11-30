package ips103.app.presentation.swing.pool;

import java.awt.Dimension;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JMenuBar;
import javax.swing.JOptionPane;
import javax.swing.KeyStroke;

import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.swing.core.ViewMenu;
import ips103.app.presentation.utils.i18n.Messages;

/** Modal measurement window; closing and Escape have exactly the Cancel behavior. */
public final class PoolFormView extends JDialog {
    private static final long serialVersionUID = 1L;
    private final PoolFormPanel panel;
    private final ViewMenu menu;

    public PoolFormView(ViewChain chain, PoolFormPanel panel) {
        super(chain.current().orElse(null), ModalityType.APPLICATION_MODAL);
        this.panel = panel;
        menu = new ViewMenu(chain);
        var bar = new JMenuBar();
        bar.add(menu);
        setJMenuBar(bar);
        setContentPane(panel);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent event) { panel.cancel(); }
        });
        getRootPane().registerKeyboardAction(event -> panel.cancel(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        retranslate();
        // Include the content's preferred height, menu and native window decorations.
        // A fixed outer height can otherwise clip Done and Cancel at the bottom.
        pack();
        int fittedHeight = Math.max(520, getHeight());
        setMinimumSize(new Dimension(940, fittedHeight));
        setSize(1000, Math.max(560, fittedHeight));
        setLocationRelativeTo(getOwner());
    }

    public void showInputError(String message) {
        JOptionPane.showMessageDialog(this, message, Messages.text("pool.input.title"), JOptionPane.ERROR_MESSAGE);
    }

    public void retranslate() {
        setTitle(Messages.text("pool.form.title"));
        menu.retranslate();
        panel.retranslate();
    }
}
