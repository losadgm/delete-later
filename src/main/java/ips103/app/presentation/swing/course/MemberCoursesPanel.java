package ips103.app.presentation.swing.course;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;

import ips103.app.presentation.swing.course.MemberCoursesViewModel.Action;
import ips103.app.presentation.utils.i18n.Messages;
import net.miginfocom.swing.MigLayout;

/** Rendering and events only; the complete content can be exercised without a window. */
public final class MemberCoursesPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private final MemberCoursesViewModel model = new MemberCoursesViewModel();
    final JTextArea title = MemberCourseCardPanel.text("");
    final JTextArea status = MemberCourseCardPanel.text("");
    final JButton refresh = new JButton();
    final List<MemberCourseCardPanel> cards = new ArrayList<>();
    private final Cards content = new Cards();
    final JScrollPane scroll = new JScrollPane(content, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
            JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
    private BiConsumer<Long, Action> action = (id, kind) -> { };
    private Runnable reload = () -> { };
    private long renderRevision;
    private Object pendingFocusCourse;

    public MemberCoursesPanel() {
        super(new BorderLayout(0, 12));
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        // Keep the action in its own fixed-width region when a wrapping title shrinks.
        var heading = new JPanel(new BorderLayout(12, 0));
        var header = new JPanel(new BorderLayout(0, 8));
        title.setFont(title.getFont().deriveFont(Font.BOLD, 25f));
        heading.add(title, BorderLayout.CENTER);
        heading.add(refresh, BorderLayout.EAST);
        header.add(heading, BorderLayout.NORTH);
        header.add(status, BorderLayout.CENTER);
        add(header, BorderLayout.NORTH);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        add(scroll, BorderLayout.CENTER);
        refresh.addActionListener(event -> reload.run());
        retranslate();
    }

    public MemberCoursesViewModel model() { return model; }

    void setActions(BiConsumer<Long, Action> action, Runnable reload) {
        this.action = action;
        this.reload = reload;
    }

    public void retranslate() { render(); }

    public void render() {
        long revision = ++renderRevision;
        var position = scroll.getViewport().getViewPosition();
        var focused = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        if (focused instanceof JButton button && SwingUtilities.isDescendingFrom(button, this)
                && button.getClientProperty("courseId") != null)
            pendingFocusCourse = button.getClientProperty("courseId");
        title.setText(Messages.text("memberCourses.title"));
        refresh.setText(Messages.text("memberCourses.refresh"));
        refresh.setMnemonic(KeyEvent.VK_R);
        refresh.getAccessibleContext().setAccessibleName(refresh.getText());
        refresh.setEnabled(!model.blocked && !model.busy());
        List<String> messages = new ArrayList<>();
        if (model.loading) messages.add(Messages.text("memberCourses.loading"));
        if (model.updating) messages.add(Messages.text("memberCourses.updating"));
        if (!model.notice.get().isBlank()) messages.add(model.notice.get());
        if (!model.loadError.get().isBlank()) messages.add(model.loadError.get());
        if (model.loaded && !model.busy() && model.courses.isEmpty()) messages.add(Messages.text("memberCourses.empty"));
        status.setText(String.join("\n", messages));
        status.getAccessibleContext().setAccessibleName(status.getText());
        content.removeAll();
        cards.clear();
        for (var course : model.courses) {
            var card = new MemberCourseCardPanel(course, model, action);
            cards.add(card);
            content.add(card, "growx, wrap");
        }
        revalidate();
        repaint();
        SwingUtilities.invokeLater(() -> {
            if (revision != renderRevision) return;
            scroll.getViewport().setViewPosition(position);
            if (pendingFocusCourse != null && !model.busy()) {
                var target = cards.stream().filter(card -> pendingFocusCourse.equals(card.course.courseId()))
                        .flatMap(card -> card.actions.stream()).filter(JButton::isEnabled).findFirst().orElse(refresh);
                if (target.isEnabled()) target.requestFocusInWindow();
                pendingFocusCourse = null;
            }
        });
    }

    private static final class Cards extends JPanel implements Scrollable {
        private static final long serialVersionUID = 1L;
        Cards() { super(new MigLayout("fillx, insets 0, gapy 12", "[0:0,grow,fill]")); }
        @Override public Dimension getPreferredScrollableViewportSize() { return new Dimension(940, 600); }
        @Override public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) { return 24; }
        @Override public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) { return Math.max(24, visible.height - 24); }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
