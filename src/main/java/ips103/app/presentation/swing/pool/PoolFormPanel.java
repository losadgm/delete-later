package ips103.app.presentation.swing.pool;

import java.awt.Color;
import java.awt.Font;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.function.Consumer;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import ips103.app.domain.value.PoolParameter;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.presentation.utils.i18n.FacilityNames;
import net.miginfocom.swing.MigLayout;

/** Editable wireframe form. It emits actions; the controller validates and saves. */
public final class PoolFormPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private final JLabel title = new JLabel();
    private final JLabel poolName = new JLabel();
    private final String storedPoolName;
    private final JLabel hint = new JLabel();
    private final JLabel status = new JLabel(" ");
    private final EnumMap<PoolParameter, JTextField> fields = new EnumMap<>(PoolParameter.class);
    private final EnumMap<PoolParameter, JLabel> labels = new EnumMap<>(PoolParameter.class);
    private final EnumMap<PoolParameter, JLabel> feedback = new EnumMap<>(PoolParameter.class);
    private final EnumMap<PoolParameter, PoolFormModel.Field> checks = new EnumMap<>(PoolParameter.class);
    private final EnumSet<PoolParameter> edited = EnumSet.noneOf(PoolParameter.class);
    private final JButton done = new JButton();
    private final JButton cancel = new JButton();
    private Consumer<PoolParameter> validate = parameter -> { };
    private Runnable submit = () -> { };
    private Runnable discard = () -> { };
    private boolean closed;
    private boolean busy;
    private String statusKey;
    private String statusText;

    public PoolFormPanel(String name) {
        super(new MigLayout("fill, wrap 3, insets 24, gap 12 18",
                "[180:200:220,fill][140:160:180,fill][grow,fill]", "[][][]20[][][][][]20[grow][][]"));
        title.setFont(title.getFont().deriveFont(Font.BOLD, 24f));
        poolName.setFont(poolName.getFont().deriveFont(Font.BOLD, 18f));
        storedPoolName = name;
        add(title, "span 3");
        add(poolName, "span 3");
        add(hint, "span 3");
        for (PoolParameter parameter : PoolParameter.values()) {
            var label = new JLabel();
            var field = new JTextField(12);
            var message = new JLabel(" ");
            field.setName(parameter.property());
            label.setLabelFor(field);
            labels.put(parameter, label);
            fields.put(parameter, field);
            feedback.put(parameter, message);
            add(label);
            add(field, "h 32!");
            add(message, "growx");
            field.getDocument().addDocumentListener(new DocumentListener() {
                private void changed() {
                    edited.add(parameter);
                    checks.remove(parameter);
                    message.setText(" ");
                }
                @Override public void insertUpdate(DocumentEvent event) { changed(); }
                @Override public void removeUpdate(DocumentEvent event) { changed(); }
                @Override public void changedUpdate(DocumentEvent event) { changed(); }
            });
            field.addActionListener(event -> validateField(parameter));
            field.addFocusListener(new FocusAdapter() {
                @Override
                public void focusLost(FocusEvent event) {
                    // Null/temporary destinations include closing, switching applications and modal popups.
                    if (event.isTemporary() || event.getOppositeComponent() == null
                            || event.getOppositeComponent() == done || event.getOppositeComponent() == cancel)
                        return;
                    SwingUtilities.invokeLater(() -> {
                        if (edited.contains(parameter))
                            validateField(parameter);
                    });
                }
            });
        }
        add(new JPanel(), "span 3, grow");
        status.setForeground(new Color(180, 40, 40));
        add(status, "span 3, growx");
        var buttons = new JPanel(new MigLayout("fillx, insets 0, gap 12", "[grow,fill][110!][110!]", ""));
        done.setName("done");
        cancel.setName("cancel");
        done.addActionListener(event -> { if (!closed && !busy) submit.run(); });
        cancel.addActionListener(event -> cancel());
        buttons.add(new JPanel(), "growx");
        buttons.add(done, "growx, h 36!");
        buttons.add(cancel, "growx, h 36!");
        add(buttons, "span 3, growx");
        retranslate();
    }

    public void setActions(Consumer<PoolParameter> validate, Runnable submit, Runnable discard) {
        this.validate = validate;
        this.submit = submit;
        this.discard = discard;
    }

    private void validateField(PoolParameter parameter) {
        if (!closed && !busy) {
            edited.remove(parameter);
            validate.accept(parameter);
        }
    }

    public Map<PoolParameter, String> texts() {
        var result = new EnumMap<PoolParameter, String>(PoolParameter.class);
        fields.forEach((parameter, field) -> result.put(parameter, field.getText()));
        return result;
    }

    public void showCheck(PoolParameter parameter, PoolFormModel.Field check) {
        edited.remove(parameter);
        checks.put(parameter, check);
        renderCheck(parameter, check);
    }

    private void renderCheck(PoolParameter parameter, PoolFormModel.Field check) {
        JLabel message = feedback.get(parameter);
        message.setForeground(check.valid() ? new Color(155, 95, 0) : new Color(180, 40, 40));
        message.setText(!check.valid() ? Messages.text(check.errorKey())
                : check.concerning() ? PoolTexts.warning(parameter) : " ");
        fields.get(parameter).getAccessibleContext().setAccessibleDescription(
                !check.valid() ? message.getText() : PoolTexts.range(parameter));
    }

    public void focus(PoolParameter parameter) {
        JTextField field = fields.get(parameter);
        field.requestFocusInWindow();
        field.selectAll();
    }

    public void setBusy(boolean busy) {
        this.busy = busy;
        done.setEnabled(!busy && !closed);
        cancel.setEnabled(!busy);
        fields.values().forEach(field -> field.setEditable(!busy));
    }

    public void cancel() {
        if (closed || busy)
            return;
        closed = true; // Suppress any queued focus validation before disposing the window.
        discard.run();
    }

    public void saved() {
        closed = true;
    }

    public void showStatus(String key) {
        statusKey = key;
        statusText = null;
        status.setText(Messages.text(key));
    }

    public void showStatusText(String text) {
        statusKey = null;
        statusText = text;
        status.setText(text);
    }

    public void clearStatus() {
        statusKey = null;
        statusText = null;
        status.setText(" ");
    }

    public void retranslate() {
        poolName.setText(FacilityNames.of(storedPoolName));
        title.setText(Messages.text("pool.form.title"));
        hint.setText(Messages.text("pool.form.hint"));
        done.setText(Messages.text("pool.done"));
        cancel.setText(Messages.text("button.cancel"));
        for (PoolParameter parameter : PoolParameter.values()) {
            labels.get(parameter).setText(PoolTexts.parameter(parameter)
                    + (parameter == PoolParameter.PH ? "" : " (ppm)"));
            fields.get(parameter).getAccessibleContext().setAccessibleName(PoolTexts.parameter(parameter));
        }
        checks.forEach(this::renderCheck);
        if (statusKey != null)
            status.setText(Messages.text(statusKey));
        else if (statusText != null)
            status.setText(statusText);
    }
}
