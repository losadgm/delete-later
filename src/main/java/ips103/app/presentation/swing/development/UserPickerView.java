package ips103.app.presentation.swing.development;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.ScrollPaneConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.user.UserService.UserSummary;
import net.miginfocom.swing.MigLayout;

/**
 * Field of the development hub that searches a user of the application: it
 * shows the users in a dropdown that grows when it is scrolled down, and the
 * chosen one starts the session.
 */
public class UserPickerView extends JPanel {
    private static final long serialVersionUID = 1L;
    /** Distance to the end of the list that loads the next batch of users. */
    private static final int LOAD_MORE_MARGIN = 40;
    private static final int POPUP_HEIGHT = 220;
    private static final Color MESSAGE = new Color(0x5F6368);
    private static final Color ERROR = new Color(0xB3261E);

    private final JLabel titleLabel = new JLabel();
    private final JLabel fieldLabel = new JLabel();
    private final JTextField field = new JTextField();
    private final JButton loginButton = new JButton();
    private final JLabel sessionLabel = new JLabel();
    private final DefaultListModel<UserSummary> users = new DefaultListModel<>();
    private final JList<UserSummary> list = new JList<>(users);
    private final JScrollPane scroll = new JScrollPane(list);
    private final JPopupMenu popup = new JPopupMenu();

    private Consumer<String> searchAction = text -> {
    };
    private Runnable moreAction = () -> {
    };
    private Consumer<UserSummary> selectAction = summary -> {
    };
    private Optional<UserSummary> signedIn = Optional.empty();
    private Optional<String> error = Optional.empty();
    private boolean updating;

    /** Creates the field, with its dropdown of users. */
    public UserPickerView() {
        super(new MigLayout("wrap 3, insets 0", "[]8[grow,fill]8[]", "[]8[]"));
        list.setCellRenderer(new UserRenderer());
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().addAdjustmentListener(event -> onScroll());
        list.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent event) {
                selectAt(event);
            }
        });
        field.addActionListener(event -> choose());
        loginButton.addActionListener(event -> choose());
        field.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent event) {
                search();
            }
        });
        field.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent event) {
                search();
            }

            @Override
            public void focusLost(FocusEvent event) {
                hidePopup();
            }
        });
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                search();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                search();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                search();
            }
        });
        popup.setFocusable(false);
        popup.setLayout(new BorderLayout());
        popup.add(scroll, BorderLayout.CENTER);
        sessionLabel.setForeground(MESSAGE);
        add(titleLabel, "span 3, growx, wrap");
        add(fieldLabel);
        add(field, "growx, h " + DevelopmentHubView.CONTROL_HEIGHT + "!");
        add(loginButton, "h " + DevelopmentHubView.CONTROL_HEIGHT + "!, wrap");
        add(sessionLabel, "span 3, growx");
        updateLoginButton();
        retranslate();
    }

    /** Applies the texts of the language in use. */
    public void retranslate() {
        titleLabel.setText(Messages.text("hub.session.title"));
        fieldLabel.setText(Messages.text("hub.session.user"));
        loginButton.setText(Messages.text("hub.session.login"));
        if (error.isPresent())
            sessionLabel.setText(error.get());
        else
            sessionLabel.setText(signedIn.map(this::signedInText).orElseGet(() -> Messages.text("hub.session.none")));
    }

    /**
     * Disables the search and its button. The labels of the section keep working:
     * they name the field and tell the user what it is for.
     */
    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        field.setEnabled(enabled);
        updateLoginButton();
        if (!enabled)
            hidePopup();
    }

    /**
     * Sets the action that searches the users with the given text.
     *
     * @param searchAction action that reloads the users from the start.
     */
    public void setSearchAction(Consumer<String> searchAction) {
        assert searchAction != null : "the action cannot be null";
        this.searchAction = searchAction;
    }

    /**
     * Sets the action that loads the next batch of users.
     *
     * @param moreAction action that appends the users that follow the last one
     *                   loaded.
     */
    public void setMoreAction(Runnable moreAction) {
        assert moreAction != null : "the action cannot be null";
        this.moreAction = moreAction;
    }

    /**
     * Sets the action of choosing a user.
     *
     * @param selectAction action that starts the session with the chosen user.
     */
    public void setSelectAction(Consumer<UserSummary> selectAction) {
        assert selectAction != null : "the action cannot be null";
        this.selectAction = selectAction;
    }

    /**
     * Replaces the users of the dropdown, which goes back to the top, and closes
     * it when there is nothing to show. The dropdown is opened by the field, not
     * by a search that nobody asked for.
     *
     * @param users users found by the last search.
     */
    public void setUsers(List<UserSummary> users) {
        assert users != null : "the users cannot be null";

        this.users.clear();
        this.users.addAll(users);
        scroll.getVerticalScrollBar().setValue(0);
        updateLoginButton();
        if (users.isEmpty())
            hidePopup();
    }

    /**
     * Adds users at the end of the dropdown.
     *
     * @param users users found after the last one of the dropdown.
     */
    public void appendUsers(List<UserSummary> users) {
        assert users != null : "the users cannot be null";

        users.forEach(this.users::addElement);
    }

    /**
     * Shows the user of the session: its username in the field and, in the
     * message under it, the username and the full name of its person. When there is no user, the field keeps its text, so the
     * search in progress is not lost.
     *
     * @param user user that started the session, empty when there is none.
     */
    public void setSignedIn(Optional<UserSummary> user) {
        assert user != null : "the user cannot be null";

        this.signedIn = user;
        this.error = Optional.empty();
        sessionLabel.setForeground(MESSAGE);
        user.ifPresent(summary -> setFieldText(summary.user().getUsername()));
        retranslate();
    }

    /**
     * Shows an error of the search in the field.
     *
     * @param message text of the error.
     */
    public void showError(String message) {
        assert message != null : "the message cannot be null";

        this.error = Optional.of(message);
        sessionLabel.setForeground(ERROR);
        sessionLabel.setText(message);
    }

    /** Closes the dropdown of users. */
    public void hidePopup() {
        popup.setVisible(false);
    }

    /**
     * Puts the field back to the state it starts with: no session and no text of
     * a search that is no longer valid.
     */
    public void reset() {
        setSignedIn(Optional.empty());
        setFieldText("");
        hidePopup();
    }

    /** Opens the dropdown of users, under the search field and as wide as it. */
    public void showPopup() {
        if (!field.isShowing() || !field.isEnabled())
            return;
        Insets insets = popup.getInsets();
        int width = Math.max(field.getWidth() - insets.left - insets.right, 1);
        scroll.setPreferredSize(new Dimension(width, POPUP_HEIGHT));
        if (!popup.isVisible())
            popup.show(field, 0, field.getHeight());
    }

    /** @return the message under the field, to be used by the tests. */
    JLabel sessionLabel() {
        return sessionLabel;
    }

    /** @return the field where the user is searched, to be used by the tests. */
    JTextField field() {
        return field;
    }

    /** @return the button that starts the session, to be used by the tests. */
    JButton loginButton() {
        return loginButton;
    }

    /** @return the dropdown of users, to be used by the tests. */
    JList<UserSummary> userList() {
        return list;
    }

    /** @return the bar that scrolls the dropdown, to be used by the tests. */
    JScrollBar scrollBar() {
        return scroll.getVerticalScrollBar();
    }

    /** @return the scroll pane of the dropdown, to be used by the tests. */
    JScrollPane scrollPane() {
        return scroll;
    }

    /** @return the dropdown of users, to be used by the tests. */
    JPopupMenu popup() {
        return popup;
    }

    private String signedInText(UserSummary summary) {
        return Messages.format("hub.session.signedIn", summary.user().getUsername(),
                summary.person().getName() + " " + summary.person().getSurname());
    }

    private void setFieldText(String text) {
        updating = true;
        field.setText(text);
        updating = false;
    }

    /** Refreshes the dropdown with the users of the text of the field. */
    private void search() {
        updateLoginButton();
        if (updating)
            return;
        searchAction.accept(field.getText());
        if (!users.isEmpty())
            showPopup();
    }

    private void onScroll() {
        JScrollBar bar = scroll.getVerticalScrollBar();
        if (bar.getMaximum() > bar.getVisibleAmount()
                && bar.getValue() + bar.getVisibleAmount() >= bar.getMaximum() - LOAD_MORE_MARGIN)
            moreAction.run();
    }

    private void selectAt(MouseEvent event) {
        int index = list.locationToIndex(event.getPoint());
        if (index < 0 || !list.getCellBounds(index, index).contains(event.getPoint()))
            return;
        list.setSelectedIndex(index);
        choose();
    }

    private void choose() {
        chosenUser().ifPresent(selectAction);
    }

    /**
     * @return the user to sign in with: the one chosen in the dropdown, or the
     *         first of the users found for the text of the field. Empty when
     *         there is nothing to sign in with.
     */
    private Optional<UserSummary> chosenUser() {
        UserSummary selected = list.getSelectedValue();
        if (selected != null)
            return Optional.of(selected);
        if (field.getText().trim().isEmpty() || users.isEmpty())
            return Optional.empty();
        return Optional.of(users.get(0));
    }

    /**
     * The button signs in with the users found for what was typed, so it is only
     * enabled while there is something to sign in with. Its state is read from
     * the field and the dropdown, so it cannot go stale.
     */
    private void updateLoginButton() {
        loginButton.setEnabled(isEnabled() && !field.getText().trim().isEmpty() && !users.isEmpty());
    }

    /** Draws a user with its username and, in brackets, the email of its person. */
    private static final class UserRenderer extends DefaultListCellRenderer {
        private static final long serialVersionUID = 1L;

        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected,
                boolean focused) {
            super.getListCellRendererComponent(list, value, index, selected, focused);
            if (value instanceof UserSummary summary)
                setText(summary.user().getUsername() + " (" + summary.person().getEmail() + ")");
            return this;
        }
    }
}
