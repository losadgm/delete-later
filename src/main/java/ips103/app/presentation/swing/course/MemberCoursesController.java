package ips103.app.presentation.swing.course;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.BiConsumer;

import javax.swing.JOptionPane;
import javax.swing.SwingWorker;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import ips103.app.CompositionRoot;
import ips103.app.presentation.swing.core.ErrorTexts;
import ips103.app.presentation.swing.core.ViewChain;
import ips103.app.presentation.swing.course.MemberCoursesViewModel.Action;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.auth.session.Principal;
import ips103.app.service.auth.session.Session;
import ips103.app.service.course.CourseEnrollmentService;
import ips103.app.service.exceptions.AccessDeniedException;
import ips103.app.service.exceptions.BusinessException;

/** Owns background service work, refreshes and protection against changed sessions. */
public final class MemberCoursesController {
    private static final Logger LOG = LoggerFactory.getLogger(MemberCoursesController.class);
    private final CourseEnrollmentService service;
    private final Session session;
    private final Principal openedBy;
    private final Long memberId;
    private final MemberCoursesPanel panel;
    private final MemberCoursesViewModel model;
    private final Tasks tasks;
    private volatile boolean closed;

    /** Operations run off the EDT; completions run on it. Injectable for deterministic tests. */
    public interface Tasks {
        <T> void run(Callable<T> operation, BiConsumer<T, Exception> completed);
    }

    public MemberCoursesController(CourseEnrollmentService service, Session session, MemberCoursesPanel panel) {
        this(service, session, panel, new BackgroundTasks());
    }

    public MemberCoursesController(CourseEnrollmentService service, Session session, MemberCoursesPanel panel, Tasks tasks) {
        this.service = service;
        this.session = session;
        this.panel = panel;
        this.model = panel.model();
        this.tasks = tasks;
        this.openedBy = session.principal().orElse(null);
        this.memberId = session.memberId().orElse(null);
        panel.setActions(this::act, this::refresh);
        refresh();
    }

    static boolean canOpen(CompositionRoot root) {
        return root.session.memberId().isPresent() && root.authorization.has(Permission.VIEW_MEMBER_COURSES);
    }

    public static Optional<MemberCoursesView> open(ViewChain chain, CompositionRoot root) {
        if (!canOpen(root)) {
            String message = Messages.text(root.session.user().isEmpty() ? "denied.NO_SESSION" : "memberCourses.noMembership");
            chain.current().ifPresent(parent -> JOptionPane.showMessageDialog(parent, message,
                    Messages.text("memberCourses.title"), JOptionPane.WARNING_MESSAGE));
            return Optional.empty();
        }
        var panel = new MemberCoursesPanel();
        var controller = new MemberCoursesController(root.courseEnrollments, root.session, panel);
        var view = new MemberCoursesView(chain, panel, controller);
        chain.attach(view, view::retranslate);
        view.setVisible(true);
        return Optional.of(view);
    }

    public void close() { closed = true; }

    private boolean validSession() {
        return !closed && memberId != null && openedBy != null && openedBy == session.principal().orElse(null);
    }

    private boolean checkSession() {
        if (closed) return false;
        if (!validSession()) {
            model.revoke();
            panel.render();
        }
        return !model.blocked;
    }

    private void requireSession() throws AccessDeniedException {
        if (!validSession()) throw new AccessDeniedException(AccessDeniedException.Reason.ANOTHER_SUBJECT,
                "The course window belongs to an earlier session");
    }

    /** Also called when the window becomes active, to pick up promotions from other clients. */
    public void refresh() {
        if (!checkSession() || model.busy()) return;
        model.loading = true;
        model.loaded = false;
        model.loadError = () -> "";
        panel.render();
        tasks.run(() -> { requireSession(); return service.listAvailable(memberId); }, (courses, error) -> {
            if (!checkSession()) return;
            model.loading = false;
            if (error == null) {
                model.courses = List.copyOf(courses);
                model.loaded = true;
            } else if (error instanceof AccessDeniedException) {
                model.revoke();
            } else {
                LOG.warn("Cannot refresh member courses", error);
                model.loadError = () -> error instanceof BusinessException business ? ErrorTexts.of(business)
                        : Messages.text("memberCourses.loadFailed");
            }
            panel.render();
        });
    }

    void act(long courseId, Action action) {
        if (!checkSession()) return;
        var course = model.courses.stream().filter(row -> row.courseId() == courseId).findFirst();
        if (course.isEmpty() || !model.canAct(course.orElseThrow(), action)) return;
        model.updating = true;
        model.notice = () -> "";
        panel.render();
        tasks.run(() -> {
            requireSession();
            return switch (action) {
                case SIGN_UP -> service.signUp(memberId, courseId);
                case JOIN_WAITING_LIST -> service.joinWaitingList(memberId, courseId);
                case QUIT -> service.quit(memberId, courseId);
            };
        }, (result, error) -> {
            if (!checkSession()) return;
            model.updating = false;
            if (error instanceof AccessDeniedException) {
                model.revoke();
                panel.render();
                return;
            }
            if (error == null) {
                String key = switch (action) {
                    case SIGN_UP -> "memberCourses.signedUp";
                    case JOIN_WAITING_LIST -> "memberCourses.joined";
                    case QUIT -> "memberCourses.left";
                };
                model.notice = () -> Messages.format(key, course.orElseThrow().name());
            } else {
                LOG.warn("Cannot update course enrollment", error);
                model.notice = () -> error instanceof BusinessException business ? ErrorTexts.of(business)
                        : Messages.text("memberCourses.updateFailed");
            }
            // Re-read the entire catalog, including positions and promoted membership.
            // Failures also reload: rejected stale actions never change into another action.
            refresh();
        });
    }

    private static final class BackgroundTasks implements Tasks {
        @Override public <T> void run(Callable<T> operation, BiConsumer<T, Exception> completed) {
            new SwingWorker<T, Void>() {
                @Override protected T doInBackground() throws Exception { return operation.call(); }
                @Override protected void done() {
                    T result;
                    try { result = get(); }
                    catch (InterruptedException error) {
                        Thread.currentThread().interrupt(); completed.accept(null, error); return;
                    } catch (ExecutionException error) {
                        Throwable cause = error.getCause();
                        completed.accept(null, cause instanceof Exception exception ? exception : new IllegalStateException(cause));
                        return;
                    }
                    completed.accept(result, null);
                }
            }.execute();
        }
    }
}
