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

/** Window with the requests over personal data the administrator has to answer. */
public final class PersonalDataRequestsView extends JFrame {
    private static final long serialVersionUID = 1L;
    private final ViewMenu menu;
    private final PersonalDataRequestsPanel panel;

    /**
     * Creates the window.
     *
     * @param chain chain of views the window belongs to.
     * @param panel the requests.
     */
    public PersonalDataRequestsView(ViewChain chain, PersonalDataRequestsPanel panel) {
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
        setSize(1000, 720);
        setMinimumSize(new Dimension(780, 480));
        setLocationRelativeTo(chain.current().orElse(null));
        retranslate();
    }

    /**
     * Asks where to save the data of a person.
     *
     * @param suggestedName name of the file offered.
     * @return the file chosen, empty if the administrator cancels.
     */
    public Optional<Path> chooseFile(String suggestedName) {
        return DownloadChooser.choose(this, Messages.text("personaldata.requests.download.title"), suggestedName);
    }

    /** Applies the language selected in any window of the application. */
    public void retranslate() {
        setTitle(Messages.text("personaldata.requests.title"));
        menu.retranslate();
        panel.retranslate();
    }
}
