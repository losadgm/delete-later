package ips103.app.presentation.swing.ticket.detail;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import ips103.app.domain.entity.Ticket;
import ips103.app.domain.entity.TicketComment;
import ips103.app.domain.entity.TicketHistoryEntry;
import ips103.app.domain.value.TicketStatus;
import ips103.app.presentation.swing.ticket.Notice;
import ips103.app.presentation.swing.ticket.TicketTexts;
import ips103.app.presentation.utils.i18n.Messages;
import net.miginfocom.swing.MigLayout;

/**
 * Contents of the detail of a ticket, the same for its author and its
 * assignee: its data, its conversation on the left and its history on the
 * right. The author replies in the conversation; the assignee asks for details
 * or closes it.
 *
 * <p>
 * It is a panel so it can live in two places: inside its own window
 * ({@link TicketDetailView}) or embedded on the right side of the window of the
 * latest tickets of the administrator.
 */
public class TicketDetailPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final int REPLY_ROWS = 4;

    private final TicketDetailViewModel model;
    /** Whether the panel lives inside another window instead of in its own. */
    private final boolean embedded;

    private final JLabel referenceLabel = new JLabel();
    private final JLabel statusLabel = new JLabel();
    private final JButton requestDetailsButton = new JButton();
    private final JButton closeTicketButton = new JButton();

    private final JLabel facilityCaption = caption();
    private final JLabel facilityValue = new JLabel();
    private final JLabel typeCaption = caption();
    private final JLabel typeValue = new JLabel();
    private final JLabel openedByCaption = caption();
    private final JLabel openedByValue = new JLabel();
    private final JLabel assigneeCaption = caption();
    private final JLabel assigneeValue = new JLabel();
    private final JLabel openedOnCaption = caption();
    private final JLabel openedOnValue = new JLabel();
    private final JLabel updatedCaption = caption();
    private final JLabel updatedValue = new JLabel();

    private final JLabel descriptionTitle = new JLabel();
    private final JTextArea descriptionArea = new JTextArea(3, 40);
    private final Notice waitingNotice = new Notice(Notice.Kind.WARNING);

    private final JLabel conversationTitle = new JLabel();
    private final CommentsPanel commentsPanel = new CommentsPanel();
    private final JScrollPane commentsScroll = new JScrollPane(commentsPanel);
    private final JPanel replyPanel = new JPanel(new MigLayout("wrap 1, fillx, insets 10 0 0 0", "[grow,fill]"));
    private final JLabel replyLabel = new JLabel();
    private final JTextArea replyArea = new JTextArea(REPLY_ROWS, 40);
    private final JLabel replyHint = new JLabel();
    private final JButton sendButton = new JButton();
    private final JLabel replyLockedLabel = new JLabel();

    private final JLabel historyTitle = new JLabel();
    private final JLabel historyNote = new JLabel();
    private final JTextArea historyArea = new JTextArea();

    private final JButton closeWindowButton = new JButton();

    /** Title of the ticket shown ("#12 · Gym"), used by the window that holds the panel. */
    private String title = "";

    private Consumer<String> sendAction = text -> {
    };
    private Runnable requestDetailsAction = () -> {
    };
    private Runnable closeTicketAction = () -> {
    };
    private Runnable closeAction = () -> {
    };
    private Consumer<String> titleListener = text -> {
    };

    /**
     * Creates the panel.
     *
     * @param model    state of the detail.
     * @param embedded whether the panel lives inside another window (true) or
     *                 in its own window (false). It only changes the text of the
     *                 button that closes it.
     */
    public TicketDetailPanel(TicketDetailViewModel model, boolean embedded) {
        super(new MigLayout("wrap 1, fill, insets 16 20 16 20", "[grow,fill]"));
        assert model != null : "model cannot be null";

        this.model = model;
        this.embedded = embedded;
        referenceLabel.setFont(referenceLabel.getFont().deriveFont(Font.BOLD, 20f));
        statusLabel.setOpaque(true);
        statusLabel.setFont(statusLabel.getFont().deriveFont(Font.BOLD));
        statusLabel.setBorder(BorderFactory.createEmptyBorder(3, 10, 3, 10));
        descriptionTitle.setFont(descriptionTitle.getFont().deriveFont(Font.BOLD));
        descriptionArea.setEditable(false);
        descriptionArea.setLineWrap(true);
        descriptionArea.setWrapStyleWord(true);
        conversationTitle.setFont(conversationTitle.getFont().deriveFont(Font.BOLD, 14f));
        historyTitle.setFont(historyTitle.getFont().deriveFont(Font.BOLD, 14f));
        historyNote.setForeground(TicketTexts.MUTED);
        historyArea.setEditable(false);
        historyArea.setLineWrap(true);
        historyArea.setWrapStyleWord(true);
        replyLabel.setFont(replyLabel.getFont().deriveFont(Font.BOLD));
        replyArea.setLineWrap(true);
        replyArea.setWrapStyleWord(true);
        replyHint.setForeground(TicketTexts.MUTED);
        replyLockedLabel.setForeground(TicketTexts.MUTED);
        commentsScroll.setBorder(BorderFactory.createEmptyBorder());
        commentsScroll.getViewport().setBackground(Color.WHITE);
        historyArea.setBackground(Color.WHITE);
        commentsScroll.getVerticalScrollBar().setUnitIncrement(16);
        sendButton.putClientProperty("JButton.buttonType", "default");

        wire();
        build();
        model.addListener(this::refresh);
        retranslate();
    }

    /** Applies the texts of the language in use. */
    public void retranslate() {
        TicketTexts.label(requestDetailsButton, Messages.text("ticket.detail.requestDetails"));
        TicketTexts.label(closeTicketButton, Messages.text("ticket.detail.close"));
        facilityCaption.setText(Messages.text("ticket.detail.facility"));
        typeCaption.setText(Messages.text("ticket.detail.type"));
        openedByCaption.setText(Messages.text("ticket.detail.openedBy"));
        assigneeCaption.setText(Messages.text("ticket.detail.assignee"));
        openedOnCaption.setText(Messages.text("ticket.detail.openedOn"));
        updatedCaption.setText(Messages.text("ticket.detail.updated"));
        descriptionTitle.setText(Messages.text("ticket.detail.description"));
        TicketTexts.label(replyLabel, Messages.text("ticket.detail.reply"), replyArea);
        TicketTexts.label(sendButton, Messages.text("ticket.detail.send"));
        historyNote.setText("<html>" + Messages.text("ticket.detail.historyNote") + "</html>");
        TicketTexts.label(closeWindowButton,
                Messages.text(embedded ? "ticket.detail.closePanel" : "ticket.detail.closeWindow"));
        refresh();
        revalidate();
        repaint();
    }

    /** @param action action that sends a reply written in the conversation. */
    public void setSendAction(Consumer<String> action) {
        assert action != null : "the action cannot be null";
        this.sendAction = action;
    }

    /** @param action action that asks the author for more details. */
    public void setRequestDetailsAction(Runnable action) {
        assert action != null : "the action cannot be null";
        this.requestDetailsAction = action;
    }

    /** @param action action that closes the ticket. */
    public void setCloseTicketAction(Runnable action) {
        assert action != null : "the action cannot be null";
        this.closeTicketAction = action;
    }

    /**
     * @param action action that closes the panel: it disposes its window, or
     *               hides the detail of the window that holds it.
     */
    public void setCloseAction(Runnable action) {
        assert action != null : "the action cannot be null";
        this.closeAction = action;
    }

    /** @param listener receives the title of the ticket each time it changes. */
    public void setTitleListener(Consumer<String> listener) {
        assert listener != null : "the listener cannot be null";
        this.titleListener = listener;
    }

    /** Closes the panel (see {@link #setCloseAction(Runnable)}). */
    public void close() {
        closeAction.run();
    }

    /**
     * Asks for a text in a dialog over the window that holds this panel.
     *
     * @param request what the dialog asks for.
     * @return the text written, or empty if the employee cancelled.
     */
    public Optional<String> ask(TicketTextDialog.Request request) {
        return TicketTextDialog.ask(SwingUtilities.getWindowAncestor(this), request);
    }

    /** Empties the reply box once the reply has been sent. */
    public void clearReply() {
        replyArea.setText("");
    }

    /** Shows an error in a dialog. */
    public void showError(String message) {
        JOptionPane.showMessageDialog(this, message, title, JOptionPane.ERROR_MESSAGE);
    }

    // ---------------------------------------------------------------- wiring

    private void wire() {
        requestDetailsButton.addActionListener(event -> requestDetailsAction.run());
        closeTicketButton.addActionListener(event -> closeTicketAction.run());
        sendButton.addActionListener(event -> send());
        closeWindowButton.addActionListener(event -> closeAction.run());
        replyArea.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                updateReply();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                updateReply();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                updateReply();
            }
        });
        // Enter writes a new line; Ctrl+Enter sends the reply; Esc closes the detail.
        replyArea.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.CTRL_DOWN_MASK), "send");
        replyArea.getActionMap().put("send", new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent event) {
                send();
            }
        });
        registerKeyboardAction(event -> closeAction.run(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    private void send() {
        if (sendButton.isEnabled() && model.canReply())
            sendAction.accept(replyArea.getText().strip());
    }

    // ---------------------------------------------------------------- layout

    private void build() {
        add(header(), "growx");
        add(info(), "growx");
        add(descriptionTitle, "gaptop 4");
        add(new JScrollPane(descriptionArea), "growx, hmax 90");
        add(waitingNotice, "growx, wmin 0, hidemode 3");
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, conversation(), history());
        split.setResizeWeight(0.62);
        split.setContinuousLayout(true);
        split.setBorder(BorderFactory.createEmptyBorder());
        add(split, "grow, push, gaptop 4");
        JPanel buttons = new JPanel(new MigLayout("insets 0", "push[]"));
        buttons.add(closeWindowButton);
        add(buttons, "growx");
    }

    private JPanel header() {
        JPanel header = new JPanel(new MigLayout("insets 0, fillx", "[]12[]push[]8[]"));
        header.add(referenceLabel);
        header.add(statusLabel);
        header.add(requestDetailsButton, "hidemode 3");
        header.add(closeTicketButton, "hidemode 3");
        return header;
    }

    private JPanel info() {
        JPanel info = new JPanel(new MigLayout("insets 10 14 10 14, fillx, wrap 3",
                "[grow,fill,33%]24[grow,fill,33%]24[grow,fill,33%]", "[]0[]10[]0[]"));
        info.setBackground(Color.WHITE);
        info.setBorder(BorderFactory.createLineBorder(new Color(0xD9D7CF)));
        info.add(facilityCaption);
        info.add(typeCaption);
        info.add(openedByCaption);
        info.add(facilityValue, "wmin 0");
        info.add(typeValue, "wmin 0");
        info.add(openedByValue, "wmin 0");
        info.add(assigneeCaption);
        info.add(openedOnCaption);
        info.add(updatedCaption);
        info.add(assigneeValue, "wmin 0");
        info.add(openedOnValue, "wmin 0");
        info.add(updatedValue, "wmin 0");
        return info;
    }

    private JPanel conversation() {
        JPanel panel = new JPanel(new MigLayout("wrap 1, fill, insets 12 14 12 14", "[grow,fill]",
                "[]6[grow,fill][]"));
        panel.setBackground(Color.WHITE);
        panel.setBorder(BorderFactory.createLineBorder(new Color(0xCFCDC5)));
        panel.add(conversationTitle);
        panel.add(commentsScroll, "grow, push, wmin 0");

        replyPanel.setOpaque(false);
        replyPanel.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(0xE4E2DA)));
        replyPanel.add(replyLabel);
        replyPanel.add(new JScrollPane(replyArea), "growx");
        JPanel under = new JPanel(new MigLayout("insets 0, fillx", "[grow,fill]12[]"));
        under.setOpaque(false);
        under.add(replyHint, "wmin 0");
        under.add(sendButton);
        replyPanel.add(under, "growx");
        panel.add(replyPanel, "growx, hidemode 3");
        panel.add(replyLockedLabel, "growx, wmin 0, hidemode 3, gaptop 8");
        return panel;
    }

    private JPanel history() {
        JPanel panel = new JPanel(new MigLayout("wrap 1, fill, insets 12 14 12 14", "[grow,fill]",
                "[]4[]6[grow,fill]"));
        panel.setBackground(Color.WHITE);
        panel.setBorder(BorderFactory.createLineBorder(new Color(0xCFCDC5)));
        panel.add(historyTitle);
        panel.add(historyNote, "wmin 0");
        JScrollPane scroll = new JScrollPane(historyArea);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        panel.add(scroll, "grow, push, wmin 0");
        return panel;
    }

    private static JLabel caption() {
        JLabel caption = new JLabel();
        caption.setForeground(TicketTexts.MUTED);
        caption.setFont(caption.getFont().deriveFont(caption.getFont().getSize2D() - 1f));
        return caption;
    }

    // --------------------------------------------------------------- refresh

    private void refresh() {
        Ticket ticket = model.ticket();
        if (ticket == null)
            return;
        String reference = TicketTexts.reference(ticket.getId());
        title = Messages.format("window.title.ticketDetail", reference, model.facilityName(ticket.getFacilityId()));
        titleListener.accept(title);
        referenceLabel.setText(reference);
        statusLabel.setText(TicketTexts.status(ticket.getStatus()));
        statusLabel.setForeground(TicketTexts.statusColor(ticket.getStatus()));
        statusLabel.setBackground(TicketTexts.statusBackground(ticket.getStatus()));

        refreshInfo(ticket);
        refreshActions(ticket);
        refreshWaitingNotice(ticket);
        refreshConversation();
        refreshReplyBox(ticket);
        refreshHistory();
    }

    private void refreshInfo(Ticket ticket) {
        facilityValue.setText(model.facilityName(ticket.getFacilityId()));
        typeValue.setText(TicketTexts.type(ticket.getType()));
        openedByValue.setText(nameOf(ticket.getAuthorId()));
        assigneeValue.setText(ticket.getAssigneeId() == null ? Messages.text("ticket.detail.notAssigned")
                : nameOf(ticket.getAssigneeId()));
        openedOnValue.setText(TicketTexts.dateTime(ticket.getCreatedAt()));
        updatedValue.setText(TicketTexts.dateTime(ticket.getUpdatedAt()));
        descriptionArea.setText(ticket.getDescription());
        descriptionArea.setCaretPosition(0);
    }

    /**
     * The actions only exist for the assignee, and they are only active while
     * the ticket is assigned; otherwise a tooltip says why.
     */
    private void refreshActions(Ticket ticket) {
        boolean assignee = model.viewerIsAssignee();
        requestDetailsButton.setVisible(assignee);
        closeTicketButton.setVisible(assignee);
        boolean enabled = model.canAct();
        requestDetailsButton.setEnabled(enabled);
        closeTicketButton.setEnabled(enabled);
        String why = null;
        if (assignee && ticket.getStatus() == TicketStatus.PENDING_RESPONSE)
            why = Messages.format("ticket.detail.waitingFor", nameOf(ticket.getAuthorId()));
        else if (assignee && ticket.getStatus() == TicketStatus.CLOSED)
            why = Messages.text("ticket.detail.alreadyClosed");
        requestDetailsButton.setToolTipText(why);
        closeTicketButton.setToolTipText(why);
    }

    private void refreshWaitingNotice(Ticket ticket) {
        if (model.waitingForViewer()) {
            String assignee = ticket.getAssigneeId() == null ? "" : model.employeeName(ticket.getAssigneeId());
            waitingNotice.show(Messages.format("ticket.detail.waiting.title", assignee),
                    Messages.text("ticket.detail.waiting.text"));
        } else {
            waitingNotice.hideNotice();
        }
    }

    private void refreshConversation() {
        List<TicketComment> comments = model.comments();
        conversationTitle.setText(Messages.format("ticket.detail.conversation", comments.size()));
        commentsPanel.removeAll();
        if (comments.isEmpty()) {
            JLabel empty = new JLabel(Messages.text("ticket.detail.noComments"));
            empty.setForeground(TicketTexts.MUTED);
            commentsPanel.add(empty, "growx");
        }
        String you = Messages.text("ticket.detail.you");
        for (TicketComment comment : comments)
            commentsPanel.add(new CommentCard(comment, model.employeeName(comment.getAuthorId()),
                    comment.getAuthorId() == model.viewerId(), you), "growx, wmin 0");
        commentsPanel.revalidate();
        commentsPanel.repaint();
        // The newest message is the one that matters: show the end of the conversation.
        SwingUtilities.invokeLater(() -> commentsPanel.scrollRectToVisible(
                new Rectangle(0, Math.max(0, commentsPanel.getHeight() - 1), 1, 1)));
    }

    /**
     * The author writes here. The assignee is told to use Request details...;
     * anybody else (the administrator) is only told who can write.
     */
    private void refreshReplyBox(Ticket ticket) {
        boolean canReply = model.canReply();
        replyPanel.setVisible(canReply);
        replyLockedLabel.setVisible(!canReply);
        if (canReply) {
            replyHint.setText(Messages.text(ticket.getStatus() == TicketStatus.PENDING_RESPONSE
                    ? "ticket.detail.replyHint.pending"
                    : "ticket.detail.replyHint"));
        } else if (ticket.getStatus() == TicketStatus.CLOSED) {
            replyLockedLabel.setText(Messages.text("ticket.detail.closedNoComments"));
        } else if (model.viewerIsAssignee()) {
            replyLockedLabel.setText("<html>" + Messages.text("ticket.detail.assigneeHint") + "</html>");
        } else {
            replyLockedLabel.setText("<html>" + Messages.text("ticket.detail.readOnlyHint") + "</html>");
        }
        updateReply();
    }

    private void updateReply() {
        String text = replyArea.getText();
        sendButton.setEnabled(!text.isBlank());
    }

    /** One line per entry, with its date and time first, like the comments. */
    private void refreshHistory() {
        List<TicketHistoryEntry> history = model.history();
        historyTitle.setText(Messages.format("ticket.detail.history", history.size()));
        if (history.isEmpty()) {
            historyArea.setText(Messages.text("ticket.detail.noHistory"));
        } else {
            historyArea.setText(history.stream()
                    .map(entry -> TicketTexts.historyLine(entry, this::nameOf))
                    .collect(Collectors.joining("\n\n")));
        }
        historyArea.setCaretPosition(0);
    }

    private String nameOf(long employeeId) {
        String name = model.employeeName(employeeId);
        return employeeId == model.viewerId() ? name + " " + Messages.text("ticket.detail.you") : name;
    }

    /** Panel of the comments: it takes the width of the window, so the texts wrap. */
    private static final class CommentsPanel extends JPanel implements Scrollable {
        private static final long serialVersionUID = 1L;

        CommentsPanel() {
            super(new MigLayout("wrap 1, fillx, insets 0, gap 0", "[grow,fill]"));
            setOpaque(false);
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
            return orientation == SwingConstants.VERTICAL ? visible.height : visible.width;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }
}