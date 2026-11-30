package ips103.app.presentation.swing.course;

import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.UIManager;

import ips103.app.domain.value.MemberCourseSummary;
import ips103.app.presentation.swing.course.MemberCoursesViewModel.Action;
import ips103.app.presentation.utils.i18n.FacilityNames;
import ips103.app.presentation.utils.i18n.Messages;
import net.miginfocom.swing.MigLayout;

/** One wireframe row: course information on the left, schedule and actions on the right. */
final class MemberCourseCardPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    final MemberCourseSummary course;
    final List<JButton> actions = new ArrayList<>();
    final JTextArea status;

    MemberCourseCardPanel(MemberCourseSummary course, MemberCoursesViewModel model, BiConsumer<Long, Action> action) {
        super(new MigLayout("fillx, insets 18, gapx 24", "[0:0,grow 35,fill][0:0,grow 65,fill]", "[top]"));
        this.course = course;
        setBorder(BorderFactory.createLineBorder(UIManager.getColor("Separator.foreground")));
        getAccessibleContext().setAccessibleName(course.name());
        var left = new JPanel(new MigLayout("fillx, insets 0, wrap 1", "[0:0,grow,fill]"));
        var title = text(course.name());
        title.setFont(title.getFont().deriveFont(Font.BOLD, 21f));
        left.add(title, "gapy 0 12");
        left.add(text(Messages.format("memberCourses.coach", course.coachName())));
        left.add(text(Messages.format("memberCourses.fee", MemberCourseTexts.money(course.monthlyFeeCents()))));
        left.add(text(Messages.format("memberCourses.capacity", course.capacity())));
        add(left);

        var right = new JPanel(new MigLayout("fillx, insets 0, wrap 1", "[0:0,grow,fill]"));
        right.add(text(Messages.format("memberCourses.facility", FacilityNames.of(course.facilityName()))));
        var dates = new JPanel(new MigLayout("fillx, insets 0", "[0:0,grow,fill][0:0,grow,fill]"));
        dates.add(text(Messages.format("memberCourses.start", MemberCourseTexts.date(course.startDate()))));
        dates.add(text(Messages.format("memberCourses.end", MemberCourseTexts.date(course.endDate()))));
        right.add(dates);
        right.add(text(MemberCourseTexts.schedule(course)));
        right.add(text(Messages.format("memberCourses.hours", course.sessionHours())));
        status = text(MemberCourseTexts.status(course));
        status.setFont(status.getFont().deriveFont(Font.BOLD));
        right.add(status, "gapy 10 0");
        if (!course.memberActive()) right.add(text(Messages.text("memberCourses.inactive")));
        var buttons = new JPanel(new MigLayout("insets 0, gapx 8"));
        switch (course.participation()) {
            case ENROLLED -> button(buttons, model, action, Action.QUIT, "memberCourses.quit");
            case NONE -> {
                button(buttons, model, action, Action.SIGN_UP, "memberCourses.signUp");
                if (course.freePlaces() == 0)
                    button(buttons, model, action, Action.JOIN_WAITING_LIST, "memberCourses.join");
            }
            case WAITING -> { /* Waiting rows deliberately contain no action button. */ }
        }
        if (!actions.isEmpty()) right.add(buttons);
        add(right);
    }

    private void button(JPanel parent, MemberCoursesViewModel model, BiConsumer<Long, Action> action, Action kind, String key) {
        var button = new JButton(Messages.text(key));
        button.setEnabled(model.canAct(course, kind));
        button.putClientProperty("courseId", course.courseId());
        button.getAccessibleContext().setAccessibleName(Messages.format("memberCourses.actionFor", button.getText(), course.name()));
        button.addActionListener(event -> action.accept(course.courseId(), kind));
        button.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "activate");
        button.getActionMap().put("activate", new AbstractAction() {
            private static final long serialVersionUID = 1L;
            @Override public void actionPerformed(ActionEvent event) { button.doClick(); }
        });
        actions.add(button);
        parent.add(button);
    }

    /** Plain wrapping text also keeps stored names from being interpreted as HTML. */
    static JTextArea text(String value) {
        var text = new JTextArea(value);
        text.setEditable(false);
        text.setFocusable(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setOpaque(false);
        text.setFont(UIManager.getFont("Label.font"));
        text.getAccessibleContext().setAccessibleName(value);
        return text;
    }
}
