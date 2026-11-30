package ips103.app.presentation.swing.ticket.form;

import java.awt.Color;
import java.awt.Component;
import java.awt.event.KeyEvent;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenuBar;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.Ticket;
import ips103.app.domain.value.TicketType;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.swing.core.ViewMenu;
import ips103.app.presentation.utils.i18n.Messages;
import net.miginfocom.swing.MigLayout;

/**
 * Window that opens a new ticket. It is modal and blocks the window it was born
 * from while it is open.
 */
public class NewTicketView extends JDialog {
    private static final long serialVersionUID = 1L;
    private static final Color ERROR = new Color(0xD93025);
    private static final Color MESSAGE = new Color(0x5F6368);
    private static final int TEXT_ROWS = 5;
    private static final int TEXT_COLUMNS = 32;

    private final ViewMenu viewMenu;
    private final JLabel subtitle = new JLabel();
    private final JLabel requiredHint = new JLabel();
    private final JLabel facilityLabel = new JLabel();
    private final JLabel typeLabel = new JLabel();
    private final JLabel authorLabel = new JLabel();
    private final JLabel descriptionLabel = new JLabel();
    private final JComboBox<Facility> facilityCombo = new JComboBox<>();
    private final JComboBox<TicketType> typeCombo = new JComboBox<>();
    private final JLabel authorValue = new JLabel();
    private final JTextArea descriptionArea = new JTextArea(TEXT_ROWS, TEXT_COLUMNS);
    private final JLabel counter = new JLabel(" ");
    private final JLabel status = new JLabel(" ");
    private final JButton create = new JButton();
    private final JButton cancel = new JButton();
    private final Map<String, JLabel> errors = new HashMap<>();
    private Runnable submitAction = () -> {
    };

    /**
     * Creates the window.
     *
     * @param chain chain of views the window belongs to.
     */
    public NewTicketView(ViewChain chain) {
        super(chain.current().orElse(null), ModalityType.APPLICATION_MODAL);
        assert chain != null : "the chain cannot be null";

        this.viewMenu = new ViewMenu(chain);
        typeCombo.addItem(null);
        for (TicketType type : TicketType.values())
            typeCombo.addItem(type);
        facilityCombo.setRenderer(new Labeled<Facility>(Facility::getName));
        typeCombo.setRenderer(new Labeled<TicketType>(type -> Messages.text("ticket.type." + type.name())));

        errors.put("facilityId", errorLabel());
        errors.put("type", errorLabel());

        errors.put("description", errorLabel());
        counter.setForeground(MESSAGE);
        status.setForeground(ERROR);
        descriptionArea.setLineWrap(true);
        descriptionArea.setWrapStyleWord(true);
        descriptionArea.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                changed();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                changed();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                changed();
            }
        });
        create.addActionListener(event -> submitAction.run());
        cancel.addActionListener(event -> dispose());
        getRootPane().setDefaultButton(create);
        getRootPane().registerKeyboardAction(event -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        setJMenuBar(menuBar());
        setContentPane(content());
        retranslate();
        pack();
        setLocationRelativeTo(getOwner());
    }

    /** Applies the texts of the language in use. */
    public void retranslate() {
        setTitle(Messages.text("window.title.newTicket"));
        viewMenu.retranslate();
        subtitle.setText(Messages.text("ticket.new.subtitle"));
        requiredHint.setText(Messages.text("ticket.new.required"));
        facilityLabel.setText(Messages.text("ticket.new.facility"));
        typeLabel.setText(Messages.text("ticket.new.type"));
        authorLabel.setText(Messages.text("ticket.new.openedBy"));
        descriptionLabel.setText(Messages.text("ticket.new.description"));
        create.setText(Messages.text("ticket.new.create"));
        cancel.setText(Messages.text("button.cancel"));
        updateCounter();
        facilityCombo.repaint();
        typeCombo.repaint();

        repaint();
    }

    /**
     * Sets the action of the create button.
     *
     * @param submitAction action that opens the ticket.
     */
    public void setSubmitAction(Runnable submitAction) {
        assert submitAction != null : "the action cannot be null";
        this.submitAction = submitAction;
    }

    /** @param facilities facilities the employee can choose from. */
    public void setFacilities(List<Facility> facilities) {
        facilityCombo.removeAllItems();
        facilityCombo.addItem(null);
        facilities.forEach(facilityCombo::addItem);
    }

    /** @return the id of the facility chosen, 0 if none. */
    public long facilityId() {
        Facility facility = (Facility) facilityCombo.getSelectedItem();
        return facility == null ? 0 : facility.getId();
    }

    /** @return the type chosen, {@code null} if none. */
    public TicketType type() {
        return (TicketType) typeCombo.getSelectedItem();
    }

    /**
     * @param name name of the employee who opens the ticket, shown but not
     *             editable.
     */
    public void setAuthor(String name) {
        authorValue.setText(name);
    }

    /** @return the description written in the window. */
    public String description() {
        return descriptionArea.getText();
    }

    /** Removes every error and message from the window. */
    public void clearErrors() {
        errors.values().forEach(label -> label.setText(" "));
        status.setText(" ");
    }

    /**
     * Shows a broken rule under the field it belongs to.
     *
     * @param property name of the field, as the domain names it.
     * @param text     text of the rule.
     */
    public void showError(String property, String text) {
        JLabel label = errors.get(property);
        if (label == null)
            showStatus(text);
        else
            label.setText(text);
    }

    /** @param text message shown next to the buttons, blank to clear it. */
    public void showStatus(String text) {
        status.setText(text == null || text.isBlank() ? " " : text);
    }

    /** @param message text of the confirmation shown after the ticket is opened. */
    public void showOpened(String message) {
        JOptionPane.showMessageDialog(this, message, Messages.text("ticket.new.success.title"),
                JOptionPane.INFORMATION_MESSAGE);
    }

    private void changed() {
        errors.get("description").setText(" ");
        updateCounter();
    }

    private void updateCounter() {
        counter.setText(Messages.format("ticket.new.descriptionCounter", descriptionArea.getText().length(),
                Ticket.MAX_DESCRIPTION_LENGTH));
    }

    private static JLabel errorLabel() {
        JLabel label = new JLabel(" ");
        label.setForeground(ERROR);
        return label;
    }

    private JMenuBar menuBar() {
        JMenuBar bar = new JMenuBar();
        bar.add(viewMenu);
        return bar;
    }

    private JPanel content() {
        JPanel content = new JPanel(new MigLayout("wrap 1, fillx, insets 16", "[grow,fill]", "[]4[]12[]12[]"));
        content.add(subtitle, "growx");
        content.add(requiredHint, "growx");
        content.add(form(), "growx");
        content.add(footer(), "growx");
        return content;
    }

    private JPanel form() {
        JPanel form = new JPanel(new MigLayout("wrap 2, insets 0", "[]12[grow,fill]", "[]2[]8"));
        form.add(facilityLabel);
        form.add(facilityCombo, "growx");
        form.add(errors.get("facilityId"), "skip 1, growx");
        form.add(typeLabel);
        form.add(typeCombo, "growx");
        form.add(errors.get("type"), "skip 1, growx");
        form.add(authorLabel);
        form.add(authorValue, "growx");
        form.add(descriptionLabel, "top");
        form.add(new JScrollPane(descriptionArea), "growx");
        form.add(errors.get("description"), "skip 1, growx");
        form.add(counter, "skip 1, al right");
        return form;
    }

    private JPanel footer() {
        JPanel footer = new JPanel(new MigLayout("insets 0", "[grow,fill]8[]8[]"));
        footer.add(status);
        footer.add(cancel);
        footer.add(create);
        return footer;
    }

    /**
     * Draws an item with its text in the language in use; {@code null} is the
     * placeholder.
     */
    private static final class Labeled<T> extends DefaultListCellRenderer {
        private static final long serialVersionUID = 1L;
        private final Function<T, String> text;

        Labeled(Function<T, String> text) {
            this.text = text;
        }

        @Override
        @SuppressWarnings("unchecked")
        public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected,
                boolean focused) {
            super.getListCellRendererComponent(list, value, index, selected, focused);
            setText(value == null ? Messages.text("ticket.new.choose") : text.apply((T) value));
            return this;
        }
    }

    /**
     * Chooses a facility of the list, as another window proposes it.
     *
     * @param facilityId the facility.
     */
    public void selectFacility(long facilityId) {
        for (int index = 0; index < facilityCombo.getItemCount(); index++) {
            Facility facility = facilityCombo.getItemAt(index);
            if (facility != null && facility.getId() == facilityId) {
                facilityCombo.setSelectedIndex(index);
                return;
            }
        }
    }

}
