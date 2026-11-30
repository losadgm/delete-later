package ips103.app.presentation.swing.requests.review;

import java.awt.Color;
import java.awt.Font;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.JOptionPane;
import javax.swing.JTextArea;

import net.miginfocom.swing.MigLayout;
import ips103.app.domain.value.LeaveRequestType;
import ips103.app.domain.entity.LeaveRequest;
import ips103.app.domain.value.LeaveRequestStatus;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.presentation.utils.i18n.PersonNames;
import ips103.app.service.exceptions.BusinessException;

/** Scrollable request history with Grant and Deny actions for pending requests. */
public final class TimeOffReviewPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private final JLabel title = new JLabel();
    private final JLabel message = new JLabel();
    private final JPanel rows = new JPanel(new MigLayout("wrap 7, fillx, insets 0, gap 0",
            "[grow,fill][grow,fill][50!,center][240!,fill][100!,center][100!,fill][100!,fill]", ""));
    private final JScrollPane scroll = new JScrollPane(rows);
    private List<LeaveRequest> requests = List.of();
    private Consumer<LeaveRequest> grantAction = request -> { };
    private Consumer<LeaveRequest> denyAction = request -> { };
    private BusinessException error;
    private String failureKey;

    /** Creates the queue without opening a window. */
    public TimeOffReviewPanel() {
        super(new MigLayout("wrap 1, fill, insets 20", "[grow,fill]", "[]12[]8[grow,fill]"));
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));
        add(title, "cell 0 0, growx");
        message.setForeground(new Color(180, 40, 40));
        add(message, "cell 0 1, hidemode 3");
        scroll.setBorder(BorderFactory.createLineBorder(new Color(210, 214, 220)));
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        add(scroll, "cell 0 2, grow");
        retranslate();
    }

    /** Connects the row actions. */
    public void setActions(Consumer<LeaveRequest> grant, Consumer<LeaveRequest> deny) {
        grantAction = grant;
        denyAction = deny;
    }

    /** Lists the consequences and defaults to reconsidering the decision. */
    boolean confirmGrant(LeaveRequest selected, List<LeaveRequest> conflicts) {
        String details = Messages.text("review.conflict.message") + "\n\n"
                + Messages.text("review.conflict.selected") + " " + describe(selected) + "\n\n"
                + conflicts.stream().map(this::describe).collect(Collectors.joining("\n"));
        var text = new JTextArea(details, 12, 65);
        text.setEditable(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setCaretPosition(0);
        Object[] options = { Messages.text("review.conflict.confirm"), Messages.text("review.conflict.reconsider") };
        return JOptionPane.showOptionDialog(this, new JScrollPane(text), Messages.text("review.conflict.title"),
                JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[1]) == 0;
    }

    private String describe(LeaveRequest request) {
        String category = request.getType() == LeaveRequestType.PERSONAL ? "personal" : "vacation";
        return "#" + request.getId() + " " + PersonNames.of(request.getEmployeeName(), request.getEmployeeSurname())
                + " — " + period(request) + " (" + Messages.text("review.type." + category) + ")";
    }

    /** Sorts every load: pending requests first, then decided; newest submissions first in each group. */
    public void setRequests(List<LeaveRequest> requests) {
        boolean hasNewRequest = requests.stream().mapToLong(LeaveRequest::getId).max().orElse(0)
                > this.requests.stream().mapToLong(LeaveRequest::getId).max().orElse(0);
        this.requests = requests.stream()
                .sorted(Comparator.comparing((LeaveRequest request) -> request.getStatus() != LeaveRequestStatus.PENDING)
                        .thenComparing(Comparator.comparingLong(LeaveRequest::getId).reversed()))
                .toList();
        error = null;
        failureKey = null;
        retranslate();
        if (hasNewRequest)
            scroll.getViewport().setViewPosition(new java.awt.Point(0, 0));
    }

    /** Shows a translated business error without a focus-stealing dialog. */
    public void showError(BusinessException error) {
        this.error = error;
        failureKey = null;
        retranslate();
    }

    /** Shows a generic persistence failure; details are logged by the controller. */
    public void showFailure(String key) {
        error = null;
        failureKey = key;
        retranslate();
    }

    /** Applies the current language without changing the loaded requests. */
    public void retranslate() {
        title.setText(Messages.text("review.title"));
        boolean failed = error != null || failureKey != null;
        message.setVisible(failed);
        message.setText(error != null ? error.validation()
                .map(validation -> validation.errors().stream()
                        .map(rule -> Messages.text("validation." + rule.code())).collect(Collectors.joining("; ")))
                .orElse(error.getMessage()) : failureKey == null ? "" : Messages.text(failureKey));
        var position = scroll.getViewport().getViewPosition();
        rows.removeAll();
        if (requests.isEmpty() && !failed)
            rows.add(new JLabel(Messages.text("review.empty")), "span 7, center, gapy 24");
        for (LeaveRequest request : requests) {
            String categoryKey = request.getType() == LeaveRequestType.PERSONAL ? "personal" : "vacation";
            // An erased employee keeps no name: the first cell says so and the second stays empty.
            rows.add(cell(PersonNames.erased(request.getEmployeeName(), request.getEmployeeSurname())
                    ? PersonNames.of("", "") : request.getEmployeeName()), "h 64!");
            rows.add(cell(request.getEmployeeSurname()));
            var category = cell(Messages.text("requests.type." + categoryKey + ".short"));
            category.setToolTipText(Messages.text("review.type." + categoryKey));
            rows.add(category);
            rows.add(cell(period(request)));
            var status = cell(Messages.text(switch (request.getStatus()) {
                case PENDING -> "requests.status.pending";
                case APPROVED -> "requests.status.approved";
                case DENIED -> "requests.status.denied";
            }));
            rows.add(status);
            if (request.getStatus() == LeaveRequestStatus.PENDING) {
                rows.add(button("review.grant", request, grantAction), "gap 8, h 36!");
                rows.add(button("review.deny", request, denyAction), "gap 8, h 36!, wrap");
            } else {
                rows.add(new JLabel(), "span 2, wrap");
            }
            rows.add(new JSeparator(), "span 7, growx, wrap");
        }
        rows.revalidate();
        rows.repaint();
        scroll.getViewport().setViewPosition(position);
    }

    private JLabel cell(String text) {
        var label = new JLabel(text);
        label.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        return label;
    }

    private JButton button(String key, LeaveRequest request, Consumer<LeaveRequest> action) {
        var button = new JButton(Messages.text(key));
        button.getAccessibleContext().setAccessibleName(Messages.text(key) + " " + request.getEmployeeName()
                + " " + request.getEmployeeSurname() + " " + period(request));
        button.addActionListener(event -> action.accept(request));
        return button;
    }

    private String period(LeaveRequest request) {
        var formatter = DateTimeFormatter.ofPattern("dd/MM/uuuu", Messages.locale());
        String start = formatter.format(request.getStartDate());
        return request.getStartDate().equals(request.getEndDate()) ? start : start + " - " + formatter.format(request.getEndDate());
    }
}
