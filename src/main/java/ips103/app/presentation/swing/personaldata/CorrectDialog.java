package ips103.app.presentation.swing.personaldata;

import java.awt.Color;
import java.awt.Dialog;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.KeyStroke;

import ips103.app.domain.entity.Person;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.personaldata.PersonalDataService.Correction;
import net.miginfocom.swing.MigLayout;

/**
 * Lets the person correct their personal data; a new NIF is asked for, not saved,
 * and each field tells under it why it was refused.
 */
final class CorrectDialog extends JDialog {
    private static final long serialVersionUID = 1L;
    private static final Color ERROR = new Color(0xB3261E);

    private final int version;
    private final Map<String, JTextField> controls = new LinkedHashMap<>();
    private final Map<String, JLabel> errors = new LinkedHashMap<>();
    private final Cards.Banner error = new Cards.Banner(Cards.Tone.ERROR);
    private transient Consumer<Correction> saveAction = correction -> {
    };

    /**
     * Creates the form with the data as last read.
     *
     * @param owner  window it is shown over.
     * @param person the data of the person.
     */
    CorrectDialog(Window owner, Person person) {
        super(owner, Messages.text("personaldata.correct.title"), Dialog.ModalityType.APPLICATION_MODAL);
        this.version = person.getVersion();

        JPanel body = new JPanel(new MigLayout("wrap 2, fillx, insets 16, w 520!, gap 12 4, hidemode 3",
                "[grow,fill][grow,fill]", "[]"));
        field(body, "name", "personaldata.name", person.getName(), "growx, wmin 0");
        field(body, "surname", "personaldata.surname", person.getSurname(), "growx, wmin 0");
        field(body, "email", "personaldata.email", person.getEmail(), "span 2, growx, wmin 0");
        field(body, "addressLine1", "personaldata.correct.addressLine1", person.getAddressLine1(),
                "span 2, growx, wmin 0");
        field(body, "addressLine2", "personaldata.correct.addressLine2", person.getAddressLine2(),
                "span 2, growx, wmin 0");
        field(body, "nif", "personaldata.nif", person.getNif(), "span 2, growx, wmin 0, gaptop 12");
        Cards.Banner nifNote = new Cards.Banner(Cards.Tone.INFO);
        nifNote.show(Messages.text("personaldata.correct.nifNote"));
        body.add(nifNote, "span 2, growx, wmin 0, gaptop 8");
        body.add(error, "span 2, growx, wmin 0, gaptop 8");

        JButton cancel = new JButton(Messages.text("button.cancel"));
        cancel.addActionListener(event -> dispose());
        JButton save = new JButton(Messages.text("personaldata.correct.save"));
        save.addActionListener(event -> save());
        JPanel buttons = new JPanel(new MigLayout("insets 0", "push[][]", "[]"));
        buttons.add(cancel);
        buttons.add(save);
        body.add(buttons, "span 2, growx, gaptop 16");

        setContentPane(body);
        getRootPane().registerKeyboardAction(event -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        getRootPane().setDefaultButton(save);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        pack();
        setLocationRelativeTo(owner);
    }

    /** @param action receives the data as typed when Save is pressed. */
    void setSaveAction(Consumer<Correction> action) {
        saveAction = action;
    }

    /**
     * Tells under a field why it was refused, or over the buttons when it is no field.
     *
     * @param property the field.
     * @param message  why, already translated.
     */
    void showError(String property, String message) {
        JLabel label = errors.get(property);
        if (label == null) {
            showError(message);
            return;
        }
        label.setText(message);
        label.setVisible(true);
        pack();
    }

    /**
     * Tells over the buttons why the correction could not be saved.
     *
     * @param message why, already translated.
     */
    void showError(String message) {
        error.show(message);
        pack();
    }

    /** @return the data as typed. */
    Correction typed() {
        return new Correction(version, text("nif"), text("name"), text("surname"), text("email"),
                text("addressLine1"), text("addressLine2"));
    }

    private void field(JPanel body, String property, String labelKey, String value, String constraints) {
        JTextField control = new JTextField(value);
        JLabel label = new JLabel(Messages.text(labelKey));
        label.setLabelFor(control);
        JLabel fieldError = new JLabel();
        fieldError.setForeground(ERROR);
        fieldError.setVisible(false);
        JPanel field = new JPanel(new MigLayout("wrap 1, fillx, insets 0, hidemode 3", "[grow,fill]", "[]2[]2[]"));
        field.add(label);
        field.add(control, "growx");
        field.add(fieldError, "growx, wmin 0");
        body.add(field, constraints);
        controls.put(property, control);
        errors.put(property, fieldError);
    }

    private String text(String property) {
        return controls.get(property).getText();
    }

    private void save() {
        errors.values().forEach(label -> label.setVisible(false));
        error.hideNotice();
        saveAction.accept(typed());
    }
}
