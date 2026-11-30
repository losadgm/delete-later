package ips103.app.presentation.swing.personaldata;

import java.awt.Dimension;
import java.awt.event.KeyEvent;
import java.nio.file.Path;
import java.util.Optional;

import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JMenuBar;
import javax.swing.KeyStroke;

import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.swing.core.ViewMenu;
import ips103.app.presentation.utils.i18n.Messages;

/** Window with the data the club keeps about the person signed in. */
public final class MyDataView extends JFrame {
    private static final long serialVersionUID = 1L;
    private final ViewMenu menu;
    private final MyDataPanel panel;

    /**
     * Creates the window.
     *
     * @param chain chain of views the window belongs to.
     * @param panel the data of the person.
     */
    public MyDataView(ViewChain chain, MyDataPanel panel) {
        this.panel = panel;
        menu = new ViewMenu(chain);
        JMenuBar bar = new JMenuBar();
        bar.add(menu);
        setJMenuBar(bar);
        setContentPane(panel);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        panel.setCloseAction(this::dispose);
        getRootPane().registerKeyboardAction(event -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        setSize(960, 760);
        setMinimumSize(new Dimension(760, 520));
        setLocationRelativeTo(chain.current().orElse(null));
        retranslate();
    }

    /**
     * Asks where to save the data of the person.
     *
     * @param suggestedName name of the file offered.
     * @return the file chosen, empty if the person cancels.
     */
    public Optional<Path> chooseFile(String suggestedName) {
        return DownloadChooser.choose(this, Messages.text("personaldata.download.title"), suggestedName);
    }

    /** Applies the language selected in any window of the application. */
    public void retranslate() {
        setTitle(Messages.text("personaldata.title"));
        menu.retranslate();
        panel.retranslate();
    }
}
