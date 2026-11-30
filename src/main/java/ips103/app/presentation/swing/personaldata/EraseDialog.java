package ips103.app.presentation.swing.personaldata;

import java.awt.Color;
import java.awt.Dialog;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.util.function.Consumer;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import ips103.app.presentation.utils.i18n.Messages;
import net.miginfocom.swing.MigLayout;

/**
 * Asks the person to confirm with their username that they want their data erased,
 * after telling what is erased and what the club keeps.
 */
final class EraseDialog extends JDialog {
    private static final long serialVersionUID = 1L;
    private static final Color ERROR = new Color(0xB3261E);

    private final JTextField confirmation = new JTextField();
    private final JLabel error = new JLabel();
    private final JButton erase = new JButton();
    private transient Consumer<String> confirmAction = typed -> {
    };

    /**
     * Creates the question.
     *
     * @param owner    window it is shown over.
     * @param username the username the person has to type.
     */
    EraseDialog(Window owner, String username) {
        super(owner, Messages.text("personaldata.erase.title"), Dialog.ModalityType.APPLICATION_MODAL);
        Cards.Banner warning = new Cards.Banner(Cards.Tone.WARNING);
        warning.show(Messages.text("personaldata.erase.warning"));
        Cards.Banner kept = new Cards.Banner(Cards.Tone.INFO);
        kept.show(Messages.text("personaldata.erase.kept"));
        JLabel label = new JLabel(Messages.format("personaldata.erase.confirmLabel", username));
        label.setLabelFor(confirmation);
        error.setForeground(ERROR);
        error.setVisible(false);

        JPanel body = new JPanel(new MigLayout("wrap 1, fillx, insets 16, w 520!, hidemode 2", "[grow,fill]",
                "[]12[]12[]16[]4[]2[]16[]"));
        body.add(warning, "growx, wmin 0");
        body.add(Cards.wrapped(Messages.text("personaldata.erase.effects")), "growx, wmin 0");
        body.add(kept, "growx, wmin 0");
        body.add(label, "growx");
        body.add(confirmation, "growx");
        body.add(error, "growx");

        JButton cancel = new JButton(Messages.text("button.cancel"));
        cancel.addActionListener(event -> dispose());
        erase.setText(Messages.text("personaldata.erase.confirm"));
        erase.addActionListener(event -> confirm());
        JPanel buttons = new JPanel(new MigLayout("insets 0", "push[][]", "[]"));
        buttons.add(cancel);
        buttons.add(erase);
        body.add(buttons, "growx");
        confirmation.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                typed();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                typed();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                typed();
            }
        });
        typed();

        setContentPane(body);
        getRootPane().registerKeyboardAction(event -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        getRootPane().setDefaultButton(erase);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        pack();
        setLocationRelativeTo(owner);
    }

    /** @param action receives what the person typed to confirm. */
    void setConfirmAction(Consumer<String> action) {
        confirmAction = action;
    }

    /**
     * Tells under the field why the request was refused.
     *
     * @param message why, already translated.
     */
    void showError(String message) {
        error.setText(message);
        error.setVisible(true);
        pack();
    }

    private void typed() {
        erase.setEnabled(!confirmation.getText().isBlank());
        if (error.isVisible()) {
            error.setVisible(false);
            pack();
        }
    }

    private void confirm() {
        if (erase.isEnabled())
            confirmAction.accept(confirmation.getText());
    }
}
