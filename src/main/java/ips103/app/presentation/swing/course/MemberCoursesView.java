package ips103.app.presentation.swing.course;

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

/** Window shell; layout, state and controller behavior are testable headlessly. */
public final class MemberCoursesView extends JFrame {
    private static final long serialVersionUID = 1L;
    private final MemberCoursesPanel panel;
    private final ViewMenu menu;

    public MemberCoursesView(ViewChain chain, MemberCoursesPanel panel, MemberCoursesController controller) {
        this.panel = panel;
        this.menu = new ViewMenu(chain);
        var bar = new JMenuBar();
        bar.add(menu);
        setJMenuBar(bar);
        setContentPane(panel);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowActivated(WindowEvent event) { controller.refresh(); }
            @Override public void windowClosed(WindowEvent event) { controller.close(); }
        });
        getRootPane().registerKeyboardAction(event -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        retranslate();
        setMinimumSize(new Dimension(900, 550));
        setSize(1100, 800);
        setLocationRelativeTo(chain.current().orElse(null));
    }

    public void retranslate() {
        setTitle(Messages.text("memberCourses.title"));
        menu.retranslate();
        panel.retranslate();
    }
}
