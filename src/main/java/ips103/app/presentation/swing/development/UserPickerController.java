package ips103.app.presentation.swing.development;

import java.util.List;
import java.util.Optional;

import ips103.app.AppProperties;
import ips103.app.CompositionRoot;
import ips103.app.domain.entity.User;
import ips103.app.domain.value.EmployeeCriteria;
import ips103.app.presentation.swing.CrashDialog;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.exceptions.UnexpectedException;
import ips103.app.service.user.UserService.UserSummary;

/**
 * Controller of the session section of the development hub: it searches the
 * users, growing the list as it is scrolled down, and starts the session with
 * the chosen one.
 */
public final class UserPickerController {
    private final CompositionRoot root;
    private final UserPickerView view;
    private final Runnable sessionChanged;
    private final int batchSize;
    private final EmployeeCriteria criteria = new EmployeeCriteria();

    private Optional<UserSummary> signedIn = Optional.empty();
    private Optional<User> after = Optional.empty();
    private boolean moreToLoad;

    /**
     * Creates the controller, which searches as soon as it is refreshed.
     *
     * @param root           composition root of the application: the use cases and
     *                       the session.
     * @param view           field that searches the users.
     * @param sessionChanged action run every time the user of the session changes.
     */
    public UserPickerController(CompositionRoot root, UserPickerView view, Runnable sessionChanged) {
        assert root != null : "the root cannot be null";
        assert view != null : "the view cannot be null";
        assert sessionChanged != null : "the action cannot be null";

        this.root = root;
        this.view = view;
        this.sessionChanged = sessionChanged;
        this.batchSize = AppProperties.getInt("users.batchsize");
        view.setSearchAction(this::search);
        view.setMoreAction(this::loadMore);
        view.setSelectAction(this::startSession);
    }

    /**
     * Searches the users from the start and leaves the field without a session:
     * the data of the database changed under it.
     */
    public void refresh() {
        view.reset();
        if (signedIn.isPresent())
            signOut();
        search("");
    }

    private void search(String text) {
        String searched = text == null ? "" : text.trim();
        if (signedIn.isPresent() && !searched.equals(signedIn.get().user().getUsername()))
            signOut();
        criteria.setText(searched);
        after = Optional.empty();
        find().ifPresent(view::setUsers);
    }

    private void loadMore() {
        if (!moreToLoad)
            return;
        find().ifPresent(view::appendUsers);
    }

    private Optional<List<UserSummary>> find() {
        try {
            List<UserSummary> found = root.users.findMore(criteria, after, batchSize);
            moreToLoad = found.size() == batchSize;
            after = lastUser(found).or(() -> after);
            return Optional.of(found);
        } catch (BusinessException error) {
            view.showError(error.getMessage());
            return Optional.empty();
        } catch (UnexpectedException fatal) {
            CrashDialog.show(fatal);
            return Optional.empty();
        }
    }

    private void startSession(UserSummary chosen) {
        try {
            root.session.login(root.users.principalOf(chosen.user()));
        } catch (BusinessException error) {
            view.showError(error.getMessage());
            return;
        } catch (UnexpectedException fatal) {
            CrashDialog.show(fatal);
            return;
        }
        signedIn = Optional.of(chosen);
        view.setSignedIn(signedIn);
        view.hidePopup();
        sessionChanged.run();
    }

    /**
     * Ends the session: the field no longer holds the username of the user that
     * started it.
     */
    private void signOut() {
        root.session.logout();
        signedIn = Optional.empty();
        view.setSignedIn(signedIn);
        sessionChanged.run();
    }

    private static Optional<User> lastUser(List<UserSummary> users) {
        return users.isEmpty() ? Optional.empty() : Optional.of(users.get(users.size() - 1).user());
    }
}
