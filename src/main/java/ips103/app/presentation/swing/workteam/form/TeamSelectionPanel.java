package ips103.app.presentation.swing.workteam.form;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.Serial;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

import javax.swing.DefaultListModel;
import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.ScrollPaneConstants;
import javax.swing.KeyStroke;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import ips103.app.presentation.utils.i18n.Messages;
import net.miginfocom.swing.MigLayout;

/** Autocompleting search field and selected rows of the team form. */
public final class TeamSelectionPanel extends JPanel {
    @Serial
    private static final long serialVersionUID = 1L;
    private static final int CONTROL_HEIGHT = 32;

    private final String labelKey;
    private final String placeholderKey;
    private final JLabel label = new JLabel();
    private final JLabel availabilityError = new JLabel();
    private final JTextField search = new JTextField();
    private final JButton add = new JButton();
    private final JPanel rows = new JPanel(new MigLayout("wrap 2, fillx, insets 0", "[grow,fill]12[]", "[]8"));
    private final DefaultListModel<String> suggestions = new DefaultListModel<>();
    private final JList<String> suggestionList = new JList<>(suggestions);
    private final JScrollPane suggestionScroll = new JScrollPane(suggestionList);
    private final JPopupMenu popup = new JPopupMenu();
    private List<String> choices = List.of();
    private final Set<String> selected = new LinkedHashSet<>();
    private boolean completing;
    private Runnable selectionChanged = () -> { };
    private java.util.function.Function<String, String> itemDetails;
    private final Set<String> expanded = new LinkedHashSet<>();

    /** Called after addition, removal or replacement of the selection. */
    public void setSelectionChangedAction(Runnable action) {
        selectionChanged = java.util.Objects.requireNonNull(action);
    }

    /** Supplies optional, read-only details for expandable selected rows. */
    public void setItemDetails(java.util.function.Function<String, String> details) {
        itemDetails = details;
        renderRows();
    }

    TeamSelectionPanel(String labelKey, String placeholderKey) {
        super(new MigLayout("wrap 3, fill, insets 0", "[100,align left]12[grow,fill]12[80,fill]", "[]6[]12[grow,fill]"));
        this.labelKey = labelKey;
        this.placeholderKey = placeholderKey;
        label.setLabelFor(search);
        suggestionList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        suggestionList.setFocusable(false);
        suggestionList.addListSelectionListener(event -> updateAddButton());
        suggestionScroll.setFocusable(false);
        suggestionList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent event) {
                int index = suggestionList.locationToIndex(event.getPoint());
                if (index >= 0 && suggestionList.getCellBounds(index, index).contains(event.getPoint())) {
                    suggestionList.setSelectedIndex(index);
                    complete();
                }
            }
        });
        suggestionScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        popup.setFocusable(false);
        popup.setLayout(new BorderLayout());
        popup.add(suggestionScroll, BorderLayout.CENTER);
        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                filterSuggestions();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                filterSuggestions();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                filterSuggestions();
            }
        });
        search.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent event) {
                filterSuggestions();
                if (javax.swing.SwingUtilities.isLeftMouseButton(event))
                    showSuggestions();
            }
        });
        search.addActionListener(event -> complete());
        add.addActionListener(event -> addChosenItem());
        bindKey(KeyEvent.VK_DOWN, "nextSuggestion", () -> moveSelection(1));
        bindKey(KeyEvent.VK_UP, "previousSuggestion", () -> moveSelection(-1));
        bindKey(KeyEvent.VK_ESCAPE, "dismissSuggestions", () -> {
            if (popup.isVisible())
                popup.setVisible(false);
            else {
                java.awt.Window window = javax.swing.SwingUtilities.getWindowAncestor(search);
                if (window != null)
                    window.dispose();
            }
        });
        search.addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent event) {
                popup.setVisible(false);
            }
        });
        add(label);
        add(search, "growx, h " + CONTROL_HEIGHT + "!");
        add(add, "h " + CONTROL_HEIGHT + "!, wrap");
        availabilityError.setForeground(new Color(0xB3261E));
        availabilityError.setVisible(false);
        add(availabilityError, "span 3, hidemode 3, wrap");
        JScrollPane selectedScroll = new JScrollPane(rows);
        selectedScroll.setBorder(null);
        selectedScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        add(selectedScroll, "span 3, grow, hmin 110, top");
        retranslate();
        updateAddButton();
    }

    /** Applies the language to the labels, hint and row buttons. */
    public void retranslate() {
        label.setText(Messages.text(labelKey));
        availabilityError.setText(Messages.text(labelKey + ".empty"));
        search.putClientProperty("JTextField.placeholderText", Messages.text(placeholderKey));
        search.setToolTipText(Messages.text(placeholderKey));
        add.setText(Messages.text("workTeam.new.add"));
        add.getAccessibleContext().setAccessibleName(Messages.text("workTeam.new.add") + " " + Messages.text(labelKey));
        for (java.awt.Component component : rows.getComponents()) {
            if (component instanceof JButton button) {
                String text = Messages.format("workTeam.new.remove", button.getClientProperty("item"));
                button.setToolTipText(text);
                button.getAccessibleContext().setAccessibleName(text);
            }
        }
    }

    /** Supplies choices, filtered locally as the user types. */
    public void setSuggestions(List<String> items) {
        choices = List.copyOf(items);
        filterSuggestions();
    }

    private void filterSuggestions() {
        if (completing)
            return;
        String query = normalized(search.getText().trim());
        suggestions.clear();
        choices.stream().filter(item -> !selected.contains(item) && normalized(item).contains(query))
                .distinct().forEach(suggestions::addElement);
        updateAddButton();
        availabilityError.setVisible(selected.containsAll(choices));
        revalidate();
        repaint();
        if (suggestions.isEmpty())
            popup.setVisible(false);
        else if (popup.isVisible())
            showSuggestions();
    }

    private static String normalized(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT);
    }

    private void bindKey(int key, String name, Runnable action) {
        search.getInputMap().put(KeyStroke.getKeyStroke(key, 0), name);
        search.getActionMap().put(name, new AbstractAction() {
            @Serial
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent event) {
                action.run();
            }
        });
    }

    private void moveSelection(int direction) {
        if (!popup.isVisible() || suggestions.isEmpty())
            return;
        int current = suggestionList.getSelectedIndex();
        int next = current < 0 ? (direction > 0 ? 0 : suggestions.size() - 1)
                : Math.max(0, Math.min(suggestions.size() - 1, current + direction));
        suggestionList.setSelectedIndex(next);
        suggestionList.ensureIndexIsVisible(next);
    }

    private void complete() {
        Optional<String> chosen = chosenItem();
        if (chosen.isEmpty())
            return;
        completing = true;
        try {
            search.setText(chosen.get());
        } finally {
            completing = false;
        }
        filterSuggestions();
        popup.setVisible(false);
    }

    private Optional<String> chosenItem() {
        String text = normalized(search.getText().trim());
        // A completed value takes precedence over a different highlighted row.
        for (int index = 0; index < suggestions.size(); index++) {
            String item = suggestions.get(index);
            if (normalized(item).equals(text))
                return Optional.of(item);
        }
        String highlighted = suggestionList.getSelectedValue();
        if (highlighted != null)
            return Optional.of(highlighted);
        if (text.isEmpty() || suggestions.isEmpty())
            return Optional.empty();
        return Optional.of(suggestions.firstElement());
    }

    private void updateAddButton() {
        add.setEnabled(chosenItem().isPresent());
    }

    private void addChosenItem() {
        chosenItem().ifPresent(item -> {
            selected.add(item);
            renderRows();
            search.setText("");
            filterSuggestions();
            popup.setVisible(false);
            selectionChanged.run();
            search.requestFocusInWindow();
        });
    }

    JTextField searchField() {
        return search;
    }

    JList<String> suggestionList() {
        return suggestionList;
    }

    JButton addButton() {
        return add;
    }

    JPanel selectedRows() {
        return rows;
    }

    JLabel availabilityError() {
        return availabilityError;
    }

    /** @return the selected items in addition order, as an immutable snapshot. */
    public List<String> selectedItems() {
        return List.copyOf(selected);
    }

    /** Replaces the selected items, displaying each item once. */
    public void setSelectedItems(List<String> items) {
        List<String> snapshot = List.copyOf(items);
        selected.clear();
        selected.addAll(snapshot);
        expanded.retainAll(selected);
        renderRows();
        filterSuggestions();
        selectionChanged.run();
    }

    private void renderRows() {
        rows.removeAll();
        for (String item : selected) {
            JLabel text = new JLabel("• " + item);
            JButton remove = new JButton("×");
            remove.putClientProperty("item", item);
            remove.addActionListener(event -> {
                selected.remove(item);
                expanded.remove(item);
                renderRows();
                filterSuggestions();
                selectionChanged.run();
                search.requestFocusInWindow();
            });
            if (itemDetails == null) {
                rows.add(text);
            } else {
                JPanel member = new JPanel(new MigLayout("wrap 2, fillx, insets 0", "[grow,fill]12[]"));
                member.add(text);
                javax.swing.JToggleButton toggle = new javax.swing.JToggleButton(
                        Messages.text(expanded.contains(item) ? "workTeam.schedule.hide" : "workTeam.schedule.show"));
                toggle.setSelected(expanded.contains(item));
                toggle.getAccessibleContext().setAccessibleName(toggle.getText() + " " + item);
                member.add(toggle, "growx 0, h " + CONTROL_HEIGHT + "!");
                if (expanded.contains(item)) {
                    javax.swing.JTextArea details = new javax.swing.JTextArea(itemDetails.apply(item));
                    details.setEditable(false);
                    details.setOpaque(false);
                    details.setFont(text.getFont());
                    member.add(details, "span 2, growx");
                }
                toggle.addActionListener(event -> {
                    if (toggle.isSelected())
                        expanded.add(item);
                    else
                        expanded.remove(item);
                    renderRows();
                });
                rows.add(member);
            }
            rows.add(remove, "w 80!, h " + CONTROL_HEIGHT + "!, wrap");
        }
        retranslate();
        rows.revalidate();
        rows.repaint();
    }

    private void showSuggestions() {
        if (!search.isShowing() || suggestions.isEmpty())
            return;
        int width = Math.max(1, search.getWidth() - popup.getInsets().left - popup.getInsets().right);
        suggestionScroll.setPreferredSize(new Dimension(width, 220));
        if (!popup.isVisible())
            popup.show(search, 0, search.getHeight());
    }
}
