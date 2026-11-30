package ips103.app.presentation.swing.ticket.detail;

import java.awt.Window;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.Optional;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import ips103.app.presentation.swing.ticket.Notice;
import ips103.app.presentation.swing.ticket.TicketTexts;
import ips103.app.presentation.utils.i18n.Messages;
import net.miginfocom.swing.MigLayout;

/**
 * Modal dialog that asks the assignee for a text before acting on a ticket:
 * the question of a request for details or the resolution that closes it. It
 * says what will happen, and its button is only active while there is a text.
 */
public final class TicketTextDialog extends JDialog {
    private static final long serialVersionUID = 1L;
    private static final int TEXT_ROWS = 6;
    private static final int TEXT_COLUMNS = 44;

    /**
     * What the dialog asks for.
     *
     * @param title     title of the dialog.
     * @param warning   amber warning above the text (irreversible actions), or
     *                  {@code null}.
     * @param intro     sentence that says who the text is for, or {@code null}.
     * @param label     label of the text, with its mnemonic marked with
     *                  {@code &}.
     * @param hint      hint under the text.
     * @param footnote  consequence of the action, shown above the buttons.
     * @param confirm   text of the button that acts, with its mnemonic marked.
     */
    public record Request(String title, String warning, String intro, String label, String hint,
            String footnote, String confirm) {
    }

    private final Request request;
    private final JTextArea text = new JTextArea(TEXT_ROWS, TEXT_COLUMNS);
    private final JButton confirm = new JButton();
    private final JButton cancel = new JButton();
    private String result;

    private TicketTextDialog(Window owner, Request request) {
        super(owner, ModalityType.APPLICATION_MODAL);
        this.request = request;
        setTitle(request.title());
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        TicketTexts.label(confirm, request.confirm());
        cancel.setText(Messages.text("button.cancel"));
        confirm.addActionListener(event -> acceptText());
        cancel.addActionListener(event -> dispose());
        text.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                update();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                update();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                update();
            }
        });
        // Enter writes a new line in the text; Ctrl+Enter acts; Esc cancels.
        text.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.CTRL_DOWN_MASK), "confirm");
        text.getActionMap().put("confirm", new javax.swing.AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(java.awt.event.ActionEvent event) {
                if (confirm.isEnabled())
                    acceptText();
            }
        });
        getRootPane().registerKeyboardAction(event -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        setContentPane(content());
        update();
        pack();
        setLocationRelativeTo(owner);
    }

    /**
     * Shows the dialog and waits for the employee.
     *
     * @param owner   window the dialog belongs to.
     * @param request what the dialog asks for.
     * @return the text written, or empty if the employee cancelled.
     */
    public static Optional<String> ask(Window owner, Request request) {
        assert request != null : "the request cannot be null";
        TicketTextDialog dialog = new TicketTextDialog(owner, request);
        dialog.setVisible(true);
        return Optional.ofNullable(dialog.result);
    }

    private JPanel content() {
        JPanel content = new JPanel(new MigLayout("wrap 1, fillx, insets 20 24 16 24", "[560!]"));
        if (request.warning() != null) {
            Notice warning = new Notice(Notice.Kind.WARNING);
            warning.show(request.warning(), "");
            content.add(warning, "growx, wmin 0");
        }
        if (request.intro() != null)
            content.add(new JLabel("<html>" + request.intro() + "</html>"), "growx, wmin 0");
        JLabel label = new JLabel();
        TicketTexts.label(label, request.label(), text);
        label.setFont(label.getFont().deriveFont(java.awt.Font.BOLD));
        content.add(label, "gaptop 6");
        content.add(new JScrollPane(text), "growx");
        JLabel hint = new JLabel("<html>" + request.hint() + "</html>");
        hint.setForeground(TicketTexts.MUTED);
        content.add(hint, "growx, wmin 0");
        if (request.footnote() != null) {
            JLabel footnote = new JLabel("<html>" + request.footnote() + "</html>");
            content.add(footnote, "growx, wmin 0, gaptop 6");
        }
        JPanel buttons = new JPanel(new MigLayout("insets 0", "push[]8[]"));
        buttons.add(confirm);
        buttons.add(cancel);
        content.add(buttons, "growx, gaptop 10");
        return content;
    }

    private void update() {
        confirm.setEnabled(!text.getText().isBlank());
    }

    private void acceptText() {
        result = text.getText().strip();
        dispose();
    }
}