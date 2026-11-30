package ips103.app.presentation.swing.workteam.form;

import java.awt.Dimension;
import java.awt.Color;
import java.awt.Font;
import java.awt.event.KeyEvent;
import java.io.Serial;
import java.util.Map;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JMenuBar;
import javax.swing.JPanel;
import javax.swing.JOptionPane;
import javax.swing.JTextArea;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;

import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.domain.entity.Schedule;
import ips103.app.presentation.swing.core.ViewMenu;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.workteam.WorkTeamService.CreatedWorkTeam;
import net.miginfocom.swing.MigLayout;

/** Administrator form that creates a work team. */
public final class CreateWorkTeamView extends JDialog {
    @Serial
    private static final long serialVersionUID = 1L;

    private final ViewMenu viewMenu;
    private final JLabel title = new JLabel();
    private final TeamSelectionPanel members = new TeamSelectionPanel(
            "workTeam.new.members", "workTeam.new.members.search");
    private final TeamSelectionPanel facilities = new TeamSelectionPanel(
            "workTeam.new.facilities", "workTeam.new.facilities.search");
    private final JButton create = new JButton();
    private final TeamSchedulePreviewPanel schedulePreview = new TeamSchedulePreviewPanel();
    private Map<String, Schedule> memberSchedules = Map.of();
    private final JTextArea hint = new JTextArea(2, 48);
    private final JTextArea status = new JTextArea();
    private final JScrollPane statusScroll = new JScrollPane(status);
    private BusinessException lastError;
    private Runnable submitAction = () -> { };

    /** Creates a modal form owned by the current window. */
    public CreateWorkTeamView(ViewChain chain) {
        super(chain.current().orElse(null), ModalityType.APPLICATION_MODAL);
        viewMenu = new ViewMenu(chain);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 24f));
        JPanel content = new JPanel(new MigLayout("wrap 1, fill, insets 24", "[grow,fill]",
                "[]6[]16[grow,fill]8[]12[grow,fill]8[]12[]"));
        for (JTextArea text : new JTextArea[] { hint, status }) {
            text.setEditable(false);
            text.setFocusable(false);
            text.setLineWrap(true);
            text.setWrapStyleWord(true);
            text.setOpaque(false);
            text.setFont(title.getFont().deriveFont(Font.PLAIN, 12f));
        }
        hint.setForeground(new Color(0x5F6368));
        status.setForeground(new Color(0xB3261E));
        statusScroll.setBorder(null);
        statusScroll.setVisible(false);
        content.add(title);
        content.add(hint);
        content.add(members, "grow");
        content.add(schedulePreview, "growx");
        content.add(facilities, "grow");
        content.add(statusScroll, "h 90!, hidemode 3");
        content.add(create, "align center, growx 0, w 120!, h 36!");
        create.addActionListener(event -> submitAction.run());
        getRootPane().setDefaultButton(create);
        JMenuBar bar = new JMenuBar();
        bar.add(viewMenu);
        setJMenuBar(bar);
        setContentPane(content);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        getRootPane().registerKeyboardAction(event -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        retranslate();
        setMinimumSize(new Dimension(640, 700));
        setPreferredSize(new Dimension(760, 800));
        pack();
        setLocationRelativeTo(getOwner());
    }

    /** Applies the texts of the language in use. */
    public void retranslate() {
        setTitle(Messages.text("window.title.createWorkTeam"));
        title.setText(Messages.text("workTeam.new.title"));
        create.setText(Messages.text("workTeam.new.create"));
        hint.setText(Messages.text("workTeam.new.requirements"));
        if (lastError != null)
            showBusinessError(lastError);
        members.retranslate();
        showMemberSchedules(memberSchedules);
        facilities.retranslate();
        viewMenu.retranslate();
        revalidate();
        repaint();
    }

    /** @return the member search and current selection. */
    public TeamSelectionPanel members() {
        return members;
    }

    /** @return the facility search and current selection. */
    public TeamSelectionPanel facilities() {
        return facilities;
    }

    /** Refreshes both collective coverage and the expandable individual schedules. */
    public void showMemberSchedules(Map<String, Schedule> schedules) {
        memberSchedules = Map.copyOf(schedules);
        members.setItemDetails(item -> TeamSchedulePreviewPanel.memberDetails(memberSchedules.get(item)));
        schedulePreview.setSchedules(members.selectedItems(), memberSchedules);
    }

    /** Connects the Create button to the use case. */
    public void setSubmitAction(Runnable action) {
        submitAction = action;
    }

    /** Displays translated errors without discarding the current selection. */
    public void showBusinessError(BusinessException error) {
        lastError = error;
        String message = error.validation().map(validation -> validation.errors().stream()
                .map(rule -> errorLabel(rule.property()) + Messages.text("validation." + rule.code()))
                .collect(java.util.stream.Collectors.joining("\n"))).orElse(error.getMessage());
        status.setText(message);
        status.setCaretPosition(0);
        statusScroll.setVisible(true);
        revalidate();
        repaint();
    }

    private String errorLabel(String property) {
        java.util.List<String> items = property.startsWith("members[") ? members.selectedItems()
                : property.startsWith("facilities[") ? facilities.selectedItems() : java.util.List.of();
        if (!items.isEmpty()) {
            int index = Integer.parseInt(property.substring(property.indexOf('[') + 1, property.indexOf(']')));
            if (index < items.size())
                return items.get(index) + ": ";
        }
        return "";
    }

    /** Shows the generated team identity after it has been committed. */
    public void showCreated(CreatedWorkTeam team) {
        JOptionPane.showMessageDialog(this, Messages.format("workTeam.new.created", team.name(), team.id()),
                getTitle(), JOptionPane.INFORMATION_MESSAGE);
    }

    JButton createButton() {
        return create;
    }

    JTextArea statusArea() {
        return status;
    }
}
