package ips103.app.presentation.swing.employee.form;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JMenuBar;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import ips103.app.domain.validation.ValidationError;
import ips103.app.domain.validation.ValidationResult;
import ips103.app.domain.value.WorkdayType;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.swing.core.ViewMenu;
import ips103.app.presentation.swing.personaldata.PrivacyNotice;
import ips103.app.presentation.swing.timetable.WeekTimetablePanel;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.exceptions.BusinessException;
import net.miginfocom.swing.MigLayout;

/**
 * Window that creates and edits an employee with its weekly schedule.
 */
public class EmployeeFormView extends JDialog {
    private static final long serialVersionUID = 1L;

    private static final String WORKDAY_TYPE = "workdayType";
    private static final String RULE_SEPARATOR = " · ";
    private static final Color ERROR = new Color(0xD93025);
    private static final Color MESSAGE = new Color(0x5F6368);
    /** Room for the scroll bar of the timetable. */
    private static final int SCROLL_BAR_WIDTH = 18;
    /** Slack so that the scroll bars stay hidden when the whole week fits. */
    private static final int SCROLL_SLACK = 2;
    private static final int FIELD_COLUMNS = 14;
    private static final float RULE_FONT_SIZE = 11f;
    /** A little extra width, so the window is a bit wider. */
    private static final int EXTRA_WIDTH = 48;
    /** A little extra height, so the window is just a bit taller. */
    private static final int EXTRA_HEIGHT = 8;

    private final EmployeeFormViewModel model;
    private final List<Runnable> translations = new ArrayList<>();
    private final JTextField nif = new JTextField();
    private final JTextField name = new JTextField();
    private final JTextField surname = new JTextField();
    private final JTextField email = new JTextField();
    private final JTextField addressLine1 = new JTextField();
    private final JTextField addressLine2 = new JTextField();
    private final JRadioButton fullTime = new JRadioButton();
    private final JRadioButton partTime = new JRadioButton();
    private final WeekTimetablePanel timetable;
    private final PrivacyNotice privacy = new PrivacyNotice(PrivacyNotice.Audience.EMPLOYEE);
    private final ViewMenu viewMenu;
    private final JLabel status = new JLabel(" ");
    private final Map<String, JTextField> fields = new HashMap<>();
    private final Map<String, JLabel> ruleLabels = new HashMap<>();
    private final Map<String, List<String>> shownRules = new HashMap<>();
    private Runnable applyAction = () -> {
    };

    /**
     * Creates the window of an employee, which blocks the view it was born from.
     *
     * @param chain chain of views the window belongs to.
     * @param model state of the window.
     */
    public EmployeeFormView(ViewChain chain, EmployeeFormViewModel model) {
        this(chain, model, true);
    }

    /**
     * Creates the window of an employee.
     *
     * @param chain        chain of views the window belongs to.
     * @param model        state of the window.
     * @param blocksParent whether the window blocks the one it was born from.
     */
    public EmployeeFormView(ViewChain chain, EmployeeFormViewModel model, boolean blocksParent) {
        super(chain.current().orElse(null), blocksParent ? ModalityType.APPLICATION_MODAL : ModalityType.MODELESS);
        assert model != null : "model cannot be null";

        this.model = model;
        this.viewMenu = new ViewMenu(chain);
        this.timetable = new WeekTimetablePanel(model.timetable());
        setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        setJMenuBar(menuBar());
        setContentPane(content());
        model.timetable().addChangeListener(periods -> clearRule("periods"));
        showValues();
        retranslate();
        pack();
        setSize(getWidth() + EXTRA_WIDTH, getHeight() + EXTRA_HEIGHT);
        setLocationRelativeTo(getOwner());
    }

    /** Applies the texts of the language in use. */
    public void retranslate() {
        translations.forEach(Runnable::run);
        viewMenu.retranslate();
        setTitle(Messages.text(model.isEditing() ? "window.title.edit" : "window.title.add"));
        timetable.repaint();
        revalidate();
        repaint();
    }

    /**
     * Sets the action of the apply button.
     *
     * @param applyAction action that saves the employee.
     */
    public void setApplyAction(Runnable applyAction) {
        assert applyAction != null : "the action cannot be null";
        this.applyAction = applyAction;
    }

    /**
     * Shows the broken rules under the fields that failed.
     *
     * @param error business error with the broken rules, if any.
     */
    public void showBusinessError(BusinessException error) {
        assert error != null : "the error cannot be null";

        List<ValidationError> errors = error.validation().map(ValidationResult::errors).orElseGet(List::of);
        clearRules();
        model.markErrors(errors);
        if (errors.isEmpty()) {
            setStatus(error.getMessage());
        } else {
            errors.forEach(this::showRule);
            setStatus(" ");
        }
        timetable.repaint();
    }

    private JMenuBar menuBar() {
        JMenuBar bar = new JMenuBar();
        bar.add(viewMenu);
        return bar;
    }

    private JPanel content() {
        JPanel content = new JPanel(
                new MigLayout("wrap 1, fillx, insets 12", "[grow,fill]", "[]8[]8[grow,fill]8[]"));
        content.add(personalPanel(), "growx");
        content.add(workdayPanel(), "growx");
        content.add(timetableBox(), "grow, push");
        content.add(footer(), "growx");
        return content;
    }

    private JPanel personalPanel() {
        JPanel panel = new JPanel(new MigLayout("wrap 2, fillx, insets 10", "[grow,fill]24[grow,fill]", "[]10[]"));
        titled(panel, "personal.title");
        panel.add(fieldBox("personal.name", "name", name));
        panel.add(fieldBox("personal.surname", "surname", surname));
        panel.add(fieldBox("personal.nif", "nif", nif));
        panel.add(fieldBox("personal.email", "email", email));
        panel.add(fieldBox("personal.addressLine1", "addressLine1", addressLine1), "span 2, growx");
        panel.add(fieldBox("personal.addressLine2", "addressLine2", addressLine2), "span 2, growx");
        panel.add(privacy, "span 2, growx, wmin 0, gaptop 6");
        translations.add(privacy::retranslate);
        fields.values().forEach(field -> field.setColumns(FIELD_COLUMNS));
        onText(name, "name", model::setName);
        onText(surname, "surname", model::setSurname);
        onText(nif, "nif", model::setNif);
        onText(email, "email", model::setEmail);
        onText(addressLine1, "addressLine1", model::setAddressLine1);
        onText(addressLine2, "addressLine2", model::setAddressLine2);
        return panel;
    }

    /** A field with its label and, under it, the rules it breaks. */
    private JPanel fieldBox(String labelKey, String property, JTextField field) {
        fields.put(property, field);
        JPanel box = new JPanel(new MigLayout("wrap 2, fillx, insets 0", "[]8[grow,fill]", "[]2[]"));
        box.add(label(labelKey));
        box.add(field, "growx");
        box.add(ruleLabel(property), "skip 1, growx");
        return box;
    }

    private JPanel workdayPanel() {
        JPanel panel = new JPanel(new MigLayout("wrap 2, fillx, insets 10", "[][grow,fill]", "[]6[]2[]"));
        titled(panel, "workday.title");
        ButtonGroup group = new ButtonGroup();
        group.add(fullTime);
        group.add(partTime);
        bind(fullTime::setText, "workday.fullTime");
        bind(partTime::setText, "workday.partTime");
        panel.add(fullTime);
        panel.add(label("workday.hours", WorkdayType.FULL_TIME.hoursPerDay()));
        panel.add(partTime);
        panel.add(label("workday.hours", WorkdayType.PART_TIME.hoursPerDay()));
        panel.add(ruleLabel(WORKDAY_TYPE), "span 2, growx");
        fullTime.addActionListener(event -> {
            model.setWorkdayType(WorkdayType.FULL_TIME);
            clearRule(WORKDAY_TYPE);
        });
        partTime.addActionListener(event -> {
            model.setWorkdayType(WorkdayType.PART_TIME);
            clearRule(WORKDAY_TYPE);
        });
        return panel;
    }

    /**
     * The timetable, with its title on the border, the hint at its top right and
     * the rules it breaks under the grid.
     */
    private JPanel timetableBox() {
        JPanel box = new JPanel(new MigLayout("wrap 1, fillx, insets 8", "[grow,fill]", "[]2[grow,fill]2[]"));
        titled(box, "timetable.title");
        JLabel hint = new JLabel();
        bind(hint::setText, "timetable.hint");
        hint.setForeground(MESSAGE);
        hint.setFont(hint.getFont().deriveFont(Font.PLAIN, RULE_FONT_SIZE));
        box.add(hint, "growx");
        box.add(timetableScroll(), "grow, push");
        box.add(ruleLabel("periods"), "growx");
        return box;
    }

    private JScrollPane timetableScroll() {
        timetable.setMessageHandler(this::showTimetableMessage);
        JScrollPane scroll = new JScrollPane(timetable);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        scroll.setPreferredSize(new Dimension(timetable.getPreferredSize().width + SCROLL_BAR_WIDTH,
                timetable.getPreferredSize().height + SCROLL_SLACK));
        return scroll;
    }

    /**
     * The timetable warns under the workday type, which is what has to be chosen.
     */
    private void showTimetableMessage(String message) {
        showRule(WORKDAY_TYPE, message);
    }

    private JLabel ruleLabel(String property) {
        JLabel rule = new JLabel(" ");
        rule.setForeground(ERROR);
        rule.setFont(rule.getFont().deriveFont(Font.PLAIN, RULE_FONT_SIZE));
        ruleLabels.put(property, rule);
        return rule;
    }

    private JPanel footer() {
        JButton cancel = new JButton();
        bind(cancel::setText, "button.cancel");
        JButton apply = new JButton();
        bind(apply::setText, "button.apply");
        JPanel panel = new JPanel(new MigLayout("insets 0", "[grow,fill]8[]8[]", "[]"));
        panel.add(status);
        panel.add(cancel);
        panel.add(apply);
        cancel.addActionListener(event -> dispose());
        apply.addActionListener(event -> applyAction.run());
        return panel;
    }

    private JLabel label(String key, Object... args) {
        JLabel label = new JLabel();
        bind(label::setText, key, args);
        return label;
    }

    private void titled(JComponent component, String key) {
        bind(text -> component.setBorder(BorderFactory.createTitledBorder(text)), key);
    }

    /** Sets a text now and every time the language changes. */
    private void bind(Consumer<String> setter, String key, Object... args) {
        Runnable translation = () -> setter.accept(args.length == 0 ? Messages.text(key) : Messages.format(key, args));
        translation.run();
        translations.add(translation);
    }

    private void showRule(ValidationError error) {
        showRule(propertyOf(error.property()), Messages.text("validation." + error.code()));
    }

    /** Shows a text under a field of the window, in red, without repeating it. */
    private void showRule(String property, String text) {
        List<String> shown = shownRules.computeIfAbsent(property, key -> new ArrayList<>());
        if (shown.contains(text))
            return;
        shown.add(text);
        JLabel rule = ruleLabels.get(property);
        if (rule != null)
            rule.setText(String.join(RULE_SEPARATOR, shown));
        JTextField field = fields.get(property);
        if (field != null)
            field.setBorder(failedBorder());
        if (WORKDAY_TYPE.equals(property))
            redWorkdayText(true);
    }

    /**
     * The red line of a field that fails, without changing the border of the field.
     */
    private static Border failedBorder() {
        return BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(ERROR),
                UIManager.getBorder("TextField.border"));
    }

    /** Editing a field fixes it: its red line and its rule go away. */
    private void clearRule(String property) {
        shownRules.remove(property);
        JLabel rule = ruleLabels.get(property);
        if (rule != null)
            rule.setText(" ");
        JTextField field = fields.get(property);
        if (field != null)
            field.setBorder(UIManager.getBorder("TextField.border"));
        if (WORKDAY_TYPE.equals(property))
            redWorkdayText(false);
    }

    private void redWorkdayText(boolean red) {
        Color color = red ? ERROR : UIManager.getColor("RadioButton.foreground");
        fullTime.setForeground(color);
        partTime.setForeground(color);
    }

    private void clearRules() {
        Border border = UIManager.getBorder("TextField.border");
        fields.values().forEach(field -> field.setBorder(border));
        ruleLabels.values().forEach(rule -> rule.setText(" "));
        shownRules.clear();
        redWorkdayText(false);
        setStatus(" ");
    }

    private static String propertyOf(String property) {
        return property.split("\\.|\\[")[0];
    }

    private void showValues() {
        name.setText(model.name());
        surname.setText(model.surname());
        nif.setText(model.nif());
        email.setText(model.email());
        addressLine1.setText(model.addressLine1());
        addressLine2.setText(model.addressLine2());
        fullTime.setSelected(model.workdayType().orElse(null) == WorkdayType.FULL_TIME);
        partTime.setSelected(model.workdayType().orElse(null) == WorkdayType.PART_TIME);
    }

    private void setStatus(String message) {
        setStatus(message, MESSAGE);
    }

    private void setStatus(String message, Color color) {
        status.setForeground(color);
        status.setText(message == null || message.isBlank() ? " " : message);
    }

    private void onText(JTextField field, String property, Consumer<String> setter) {
        field.getDocument().addDocumentListener(new DocumentListener() {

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

            private void changed() {
                setter.accept(field.getText());
                clearRule(property);
            }
        });
    }
}
