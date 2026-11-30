package ips103.app.presentation.swing.course;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Component;
import java.awt.Container;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.ResourceBundle;
import java.util.concurrent.Callable;
import java.util.function.BiConsumer;

import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;
import javax.swing.KeyStroke;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.User;
import ips103.app.domain.validation.ValidationResult;
import ips103.app.domain.value.CourseParticipation;
import ips103.app.domain.value.MemberCourseSummary;
import ips103.app.persistence.exceptions.PersistenceException;
import ips103.app.persistence.memory.InMemoryCommandExecutor;
import ips103.app.persistence.memory.InMemoryUnitOfWork;
import ips103.app.presentation.swing.course.MemberCoursesViewModel.Action;
import ips103.app.presentation.swing.development.DevelopmentFeature;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.auth.session.Principal;
import ips103.app.service.auth.session.Session;
import ips103.app.service.course.CourseEnrollmentService;
import ips103.app.service.exceptions.AccessDeniedException;
import ips103.app.service.exceptions.BusinessException;

class MemberCoursesPresentationTest {
    @Test void rendersAllFourStatesWithExactEnglishLabelsAndFullCourseSignupDisabled() throws Exception {
        edt(() -> {
            var f = new Fixture();
            f.load(List.of(row(1, CourseParticipation.NONE, 5, true), row(2, CourseParticipation.NONE, 0, true),
                    row(3, CourseParticipation.ENROLLED, 0, true), row(4, CourseParticipation.WAITING, 0, true)));
            assertEquals("Available courses", f.panel.title.getText());
            assertEquals(List.of("5 spots left", "Course full", "Enrolled", "In waiting list (position 2)"),
                    f.panel.cards.stream().map(card -> card.status.getText()).toList());
            assertEquals(List.of("Sign up"), labels(f.panel.cards.get(0)));
            assertTrue(f.panel.cards.get(0).actions.get(0).isEnabled());
            assertEquals(List.of("Sign up", "Join waiting list"), labels(f.panel.cards.get(1)));
            assertFalse(f.panel.cards.get(1).actions.get(0).isEnabled());
            assertTrue(f.panel.cards.get(1).actions.get(1).isEnabled());
            assertEquals(List.of("Quit"), labels(f.panel.cards.get(2)));
            assertTrue(f.panel.cards.get(2).actions.get(0).isEnabled());
            assertTrue(f.panel.cards.get(3).actions.isEmpty());
        });
    }

    @Test void inactiveMembersCanQuitButCannotSignUpOrJoinAQueue() throws Exception {
        edt(() -> {
            var f = new Fixture();
            f.load(List.of(row(1, CourseParticipation.NONE, 5, false), row(2, CourseParticipation.NONE, 0, false),
                    row(3, CourseParticipation.ENROLLED, 0, false), row(4, CourseParticipation.WAITING, 0, false)));
            assertFalse(f.panel.cards.get(0).actions.get(0).isEnabled());
            assertTrue(f.panel.cards.get(1).actions.stream().noneMatch(JButton::isEnabled));
            assertTrue(f.panel.cards.get(2).actions.get(0).isEnabled());
            assertTrue(f.panel.cards.get(3).actions.isEmpty());
            assertTrue(text(f.panel.cards.get(0)).contains("Membership inactive"));
            f.controller.act(1, Action.SIGN_UP);
            f.controller.act(2, Action.JOIN_WAITING_LIST);
            f.controller.act(4, Action.QUIT);
            f.controller.act(999, Action.SIGN_UP);
            assertTrue(f.tasks.jobs.isEmpty());
        });
    }

    @ParameterizedTest @EnumSource(Action.class)
    void actionsRunOnceAndReloadTheWholeCatalogBeforeReenablingButtons(Action action) throws Exception {
        edt(() -> {
            var f = new Fixture();
            var initial = row(1, action == Action.QUIT ? CourseParticipation.ENROLLED : CourseParticipation.NONE,
                    action == Action.SIGN_UP ? 2 : 0, true);
            f.load(List.of(initial));
            f.service.after = List.of(row(1, switch (action) {
                case SIGN_UP -> CourseParticipation.ENROLLED;
                case JOIN_WAITING_LIST -> CourseParticipation.WAITING;
                case QUIT -> CourseParticipation.NONE;
            }, action == Action.QUIT ? 1 : 0, true));
            JButton button = f.panel.cards.get(0).actions.get(action == Action.JOIN_WAITING_LIST ? 1 : 0);
            button.doClick(0);
            assertTrue(f.panel.model().updating);
            assertFalse(f.panel.refresh.isEnabled());
            assertTrue(f.panel.cards.get(0).actions.stream().noneMatch(JButton::isEnabled));
            button.doClick(0); // a retained old button cannot submit another action
            f.controller.act(1, action);
            f.controller.refresh();
            assertEquals(1, f.tasks.jobs.size());
            assertTrue(f.service.calls.isEmpty(), "service calls are scheduled rather than run in event handlers");
            f.tasks.complete();
            assertEquals(List.of(action + ":7:1"), f.service.calls);
            assertTrue(f.panel.model().loading);
            assertFalse(f.panel.refresh.isEnabled());
            assertEquals(1, f.tasks.jobs.size(), "every action schedules a catalog reload");
            f.tasks.complete();
            assertEquals(2, f.service.lists);
            assertEquals(f.service.after, f.panel.model().courses);
            assertTrue(f.panel.refresh.isEnabled());
            assertFalse(f.panel.model().busy());
        });
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void staleRequestsReloadAndNeverFallBackToAnotherAction(boolean joining) throws Exception {
        edt(() -> {
            var f = new Fixture();
            f.load(List.of(row(1, CourseParticipation.NONE, joining ? 0 : 1, true)));
            f.service.after = List.of(row(1, CourseParticipation.NONE, joining ? 3 : 0, true));
            f.service.actionFailure = new BusinessException(ValidationResult.valid().add("courseId",
                    joining ? "courseEnrollment.course.hasPlaces" : "courseEnrollment.course.full"));
            f.controller.act(1, joining ? Action.JOIN_WAITING_LIST : Action.SIGN_UP);
            f.tasks.all();
            assertEquals(List.of((joining ? Action.JOIN_WAITING_LIST : Action.SIGN_UP) + ":7:1"), f.service.calls);
            assertEquals(2, f.service.lists);
            assertTrue(f.panel.status.getText().contains(joining ? "free places" : "is full"));
            assertEquals(joining ? "3 spots left" : "Course full", f.panel.cards.get(0).status.getText());
        });
    }

    @Test void initialLoadingEmptyFailureAndRetryStatesAreVisible() throws Exception {
        edt(() -> {
            var f = new Fixture();
            assertEquals(0, f.service.lists);
            assertTrue(f.panel.status.getText().contains("Loading courses"));
            assertFalse(f.panel.refresh.isEnabled());
            f.service.listFailure = new PersistenceException("private database path");
            f.tasks.complete();
            assertTrue(f.panel.status.getText().contains("Unable to load courses"));
            assertFalse(f.panel.status.getText().contains("private database path"));
            assertTrue(f.panel.refresh.isEnabled());
            f.service.listFailure = null;
            f.panel.refresh.doClick(0);
            f.tasks.complete();
            assertTrue(f.panel.status.getText().contains("No ongoing or upcoming courses"));
        });
    }

    @Test void failedReloadKeepsOldRowsDisabledUntilASuccessfulRefresh() throws Exception {
        edt(() -> {
            var f = new Fixture();
            f.load(List.of(row(1, CourseParticipation.NONE, 2, true)));
            f.controller.refresh();
            f.service.listFailure = new PersistenceException("failure");
            f.tasks.complete();
            assertFalse(f.panel.cards.get(0).actions.get(0).isEnabled());
            assertFalse(f.panel.model().loaded);
            f.controller.act(1, Action.SIGN_UP);
            assertTrue(f.tasks.jobs.isEmpty());
            f.service.listFailure = null;
            f.panel.refresh.doClick(0);
            f.tasks.complete();
            assertTrue(f.panel.cards.get(0).actions.get(0).isEnabled());
        });
    }

    @Test void unconfirmedMutationShowsFriendlyErrorAndReloadsWithoutAutomaticRetry() throws Exception {
        edt(() -> {
            var f = new Fixture();
            f.load(List.of(row(1, CourseParticipation.NONE, 2, true)));
            f.service.actionFailure = new PersistenceException("private SQL");
            f.controller.act(1, Action.SIGN_UP);
            f.tasks.all();
            assertTrue(f.panel.status.getText().contains("could not be confirmed"));
            assertFalse(f.panel.status.getText().contains("private SQL"));
            assertEquals(1, f.service.calls.size());
            assertEquals(2, f.service.lists);
        });
    }

    @Test void successfulMutationWithFailedReloadKeepsConfirmationAndDisablesStaleRows() throws Exception {
        edt(() -> {
            var f = new Fixture();
            f.load(List.of(row(1, CourseParticipation.NONE, 2, true)));
            f.controller.act(1, Action.SIGN_UP);
            f.tasks.complete();
            f.service.listFailure = new PersistenceException("failed reload");
            f.tasks.complete();
            assertTrue(f.panel.status.getText().contains("You are enrolled in Course 1"));
            assertTrue(f.panel.status.getText().contains("Unable to load courses"));
            assertFalse(f.panel.cards.get(0).actions.get(0).isEnabled());
        });
    }

    @Test void activationRefreshesPromotionsAndQueuePositions() throws Exception {
        edt(() -> {
            var f = new Fixture();
            f.load(List.of(row(1, CourseParticipation.WAITING, 0, true)));
            f.service.rows = List.of(row(1, CourseParticipation.ENROLLED, 0, true));
            f.controller.refresh(); // same entry point used by windowActivated
            f.controller.refresh(); // an already pending refresh is not duplicated
            assertEquals(1, f.tasks.jobs.size());
            f.tasks.complete();
            assertEquals("Enrolled", f.panel.cards.get(0).status.getText());
            assertEquals(List.of("Quit"), labels(f.panel.cards.get(0)));
        });
    }

    @Test void sessionChangeBeforeBackgroundWorkPreventsServiceCallsAndClearsRows() throws Exception {
        edt(() -> {
            var f = new Fixture();
            login(f.session, 8);
            f.tasks.complete();
            assertEquals(0, f.service.lists);
            assertTrue(f.panel.cards.isEmpty());
            assertTrue(f.panel.status.getText().contains("session changed"));
            assertFalse(f.panel.refresh.isEnabled());
        });
    }

    @Test void sessionChangeDuringAListRequestDiscardsItsResult() throws Exception {
        edt(() -> {
            var f = new Fixture();
            f.service.rows = List.of(row(1, CourseParticipation.ENROLLED, 0, true));
            var job = f.tasks.take();
            job.run();
            login(f.session, 8);
            job.finish();
            assertTrue(f.panel.cards.isEmpty());
            assertTrue(f.panel.model().blocked);
        });
    }

    @Test void sessionChangeBeforeAnActionDoesNotSubmitIt() throws Exception {
        edt(() -> {
            var f = new Fixture();
            f.load(List.of(row(1, CourseParticipation.NONE, 2, true)));
            f.controller.act(1, Action.SIGN_UP);
            login(f.session, 8);
            f.tasks.all();
            assertTrue(f.service.calls.isEmpty());
            assertTrue(f.panel.cards.isEmpty());
            assertTrue(f.panel.model().blocked);
        });
    }

    @Test void sessionChangeDuringAnActionDiscardsConfirmationAndDoesNotReloadForAnotherMember() throws Exception {
        edt(() -> {
            var f = new Fixture();
            f.load(List.of(row(1, CourseParticipation.NONE, 2, true)));
            f.controller.act(1, Action.SIGN_UP);
            var job = f.tasks.take();
            job.run();
            login(f.session, 8);
            job.finish();
            assertEquals(1, f.service.calls.size());
            assertEquals(1, f.service.lists);
            assertTrue(f.panel.cards.isEmpty());
            assertFalse(f.panel.status.getText().contains("You are enrolled"));
            assertTrue(f.tasks.jobs.isEmpty());
        });
    }

    @Test void reopeningASessionForTheSameMemberStillRevokesTheOldWindow() throws Exception {
        edt(() -> {
            var f = new Fixture();
            f.load(List.of(row(1, CourseParticipation.NONE, 2, true)));
            f.session.logout();
            login(f.session, 7);
            f.controller.act(1, Action.SIGN_UP);
            assertTrue(f.panel.model().blocked);
            assertTrue(f.service.calls.isEmpty());
        });
    }

    @Test void closingTheWindowPreventsQueuedActionsAndIgnoresLateResults() throws Exception {
        edt(() -> {
            var f = new Fixture();
            f.load(List.of(row(1, CourseParticipation.NONE, 2, true)));
            f.controller.act(1, Action.SIGN_UP);
            f.controller.close();
            f.tasks.all();
            assertTrue(f.service.calls.isEmpty());
            assertEquals(1, f.service.lists);
            var second = new Fixture();
            var job = second.tasks.take();
            job.run();
            second.controller.close();
            job.finish();
            assertFalse(second.panel.model().loaded);
        });
    }

    @Test void accessDeniedByTheServiceRevokesTheCatalog() throws Exception {
        edt(() -> {
            var f = new Fixture();
            f.load(List.of(row(1, CourseParticipation.NONE, 2, true)));
            f.service.actionFailure = new AccessDeniedException(AccessDeniedException.Reason.ANOTHER_SUBJECT, "denied");
            f.controller.act(1, Action.SIGN_UP);
            f.tasks.all();
            assertTrue(f.panel.model().blocked);
            assertTrue(f.panel.cards.isEmpty());
            assertEquals(1, f.service.lists);
        });
    }

    @Test void retranslatesExistingDetailsActionsStatusDatesAndMoneyWithoutCallingServices() throws Exception {
        edt(() -> {
            var f = new Fixture();
            f.load(List.of(row(1, CourseParticipation.NONE, 5, true), row(2, CourseParticipation.NONE, 0, true),
                    row(3, CourseParticipation.ENROLLED, 0, true), row(4, CourseParticipation.WAITING, 0, true)));
            String english = text(f.panel.cards.get(0));
            assertTrue(english.contains("Coach: Alex Smith"));
            assertTrue(english.contains("Monthly fee: " + MemberCourseTexts.money(2850)));
            assertTrue(english.contains("Nov 28, 2026"));
            assertTrue(english.contains("Monday, Wednesday, 09:00 - 11:00"));
            assertTrue(english.contains("Duration: 2 hours"));
            Messages.setLocale(Locale.forLanguageTag("es-ES"));
            f.panel.retranslate();
            assertEquals("Cursos disponibles", f.panel.title.getText());
            assertEquals("Cursos disponibles", DevelopmentFeature.MEMBER_COURSES.text());
            String spanish = text(f.panel.cards.get(0));
            assertTrue(spanish.contains("Entrenador: Alex Smith"));
            assertTrue(spanish.contains("Instalación: Gimnasio"));
            assertTrue(spanish.contains("28,50"));
            assertTrue(spanish.contains("lunes, miércoles"));
            assertTrue(spanish.contains("Duración: 2 horas"));
            assertEquals("Inscrito", f.panel.cards.get(2).status.getText());
            assertEquals("En lista de espera (posición 2)", f.panel.cards.get(3).status.getText());
            assertEquals(List.of("Inscribirse", "Unirse a la lista de espera"), labels(f.panel.cards.get(1)));
            assertTrue(f.tasks.jobs.isEmpty());
            assertEquals(1, f.service.lists);
        });
    }

    @Test void englishAndSpanishCatalogKeysHaveMatchingTranslations() throws Exception {
        var english = ResourceBundle.getBundle("i18n.messages", Locale.ENGLISH);
        // Read the Spanish file directly so fallback cannot conceal a missing translation.
        var spanish = new java.util.Properties();
        try (var reader = new java.io.InputStreamReader(getClass().getResourceAsStream("/i18n/messages_es.properties"),
                java.nio.charset.StandardCharsets.UTF_8)) { spanish.load(reader); }
        var keys = english.keySet().stream().filter(key -> key.startsWith("memberCourses.")).toList();
        assertFalse(keys.isEmpty());
        keys.forEach(key -> {
            assertTrue(spanish.containsKey(key), key);
            assertFalse(english.getString(key).isBlank(), key);
            assertFalse(spanish.getProperty(key).isBlank(), key);
            if (!key.equals("memberCourses.actionFor"))
                assertNotEquals(english.getString(key), spanish.getProperty(key), key);
        });
    }

    @Test void keyboardAndAccessibleActionsUseTheCourseIdentity() throws Exception {
        edt(() -> {
            var f = new Fixture();
            f.load(List.of(row(9, CourseParticipation.NONE, 2, true)));
            JButton button = f.panel.cards.get(0).actions.get(0);
            assertEquals("Sign up: Course 9", button.getAccessibleContext().getAccessibleName());
            Object binding = button.getInputMap(JComponent.WHEN_FOCUSED).get(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0));
            assertNotNull(binding);
            button.getActionMap().get(binding).actionPerformed(new ActionEvent(button, ActionEvent.ACTION_PERFORMED, "enter"));
            f.tasks.all();
            assertEquals(List.of("SIGN_UP:7:9"), f.service.calls);
            assertEquals(KeyEvent.VK_R, f.panel.refresh.getMnemonic());
        });
    }

    @Test void launchRequiresALinkedMembershipEvenForAnAdministrator() throws Exception {
        edt(() -> {
            var root = new CompositionRoot(new InMemoryCommandExecutor(new InMemoryUnitOfWork()));
            assertFalse(MemberCoursesController.canOpen(root));
            root.session.login(Principal.fromEmployee(new User(1, 1, 1, "admin", User.Role.ADMIN), 1));
            assertFalse(MemberCoursesController.canOpen(root));
            login(root.session, 7);
            assertTrue(MemberCoursesController.canOpen(root));
        });
    }

    @Test void realServicesRefreshSignupQuitAndAnotherMembersPromotion() throws Exception {
        edt(() -> {
            var work = new InMemoryUnitOfWork();
            var executor = new InMemoryCommandExecutor(work);
            var root = new CompositionRoot(executor);
            var other = new CompositionRoot(executor);
            var now = java.time.LocalDateTime.of(2026, 11, 28, 12, 0);
            root.clock.set(now, java.time.ZoneId.of("Europe/Madrid"));
            other.clock.set(now, java.time.ZoneId.of("Europe/Madrid"));
            var facility = new ips103.app.domain.entity.Facility();
            facility.setName("Gym");
            work.forFacilities().add(facility);
            var coach = new ips103.app.domain.entity.Employee();
            coach.setNif("coach"); coach.setName("Alex"); coach.setSurname("Smith");
            coach.setEmail("coach@example.com"); coach.setAddressLine1("Test address");
            work.forEmployees().save(coach);
            for (int i = 1; i <= 3; i++) {
                var member = new ips103.app.domain.entity.Member();
                member.setNif("member-" + i); member.setName("Member " + i); member.setSurname("Test");
                member.setEmail("member" + i + "@example.com"); member.setAddressLine1("Test address");
                work.forMembers().save(member);
            }
            var course = new ips103.app.domain.entity.Course(0, 0, "Yoga", 2800, 1, 1,
                    now.toLocalDate(), now.toLocalDate().plusMonths(1), EnumSet.of(DayOfWeek.MONDAY),
                    LocalTime.of(9, 0), 1, 2, 1);
            work.forCourses().create(course);
            try {
                login(other.session, 2);
                other.courseEnrollments.signUp(2, course.getId());
                login(root.session, 1);
                var panel = new MemberCoursesPanel();
                var tasks = new Tasks();
                new MemberCoursesController(root.courseEnrollments, root.session, panel, tasks);
                tasks.all();
                assertEquals("1 spot left", panel.cards.get(0).status.getText());
                panel.cards.get(0).actions.get(0).doClick(0);
                tasks.all();
                assertEquals("Enrolled", panel.cards.get(0).status.getText());
                login(other.session, 3);
                other.courseEnrollments.joinWaitingList(3, course.getId());
                var waitingPanel = new MemberCoursesPanel();
                var waitingTasks = new Tasks();
                var waitingController = new MemberCoursesController(other.courseEnrollments, other.session, waitingPanel, waitingTasks);
                waitingTasks.all();
                assertEquals("In waiting list (position 1)", waitingPanel.cards.get(0).status.getText());
                assertTrue(waitingPanel.cards.get(0).actions.isEmpty());
                panel.cards.get(0).actions.get(0).doClick(0);
                tasks.all();
                assertEquals("Course full", panel.cards.get(0).status.getText());
                assertFalse(panel.cards.get(0).actions.get(0).isEnabled());
                assertTrue(work.forEnrollments().findActive(3, course.getId()).isPresent());
                waitingController.refresh();
                waitingTasks.all();
                assertEquals("Enrolled", waitingPanel.cards.get(0).status.getText());
                assertEquals(List.of("Quit"), labels(waitingPanel.cards.get(0)));
            } catch (BusinessException error) { throw new AssertionError(error); }
        });
    }

    @ParameterizedTest @ValueSource(strings = {"en", "es"})
    void wireframeRowsFitTheViewportAndScrollAtBothWindowWidths(String language) throws Exception {
        edt(() -> {
            Messages.setLocale(Locale.forLanguageTag(language));
            var f = new Fixture();
            f.load(List.of(row(1, CourseParticipation.NONE, 5, true), row(2, CourseParticipation.NONE, 0, true),
                    row(3, CourseParticipation.ENROLLED, 0, true), row(4, CourseParticipation.WAITING, 0, true)));
            for (int width : List.of(1100, 900, 1100)) {
                f.panel.setSize(width, 700);
                layout(f.panel);
                layout(f.panel);
                var content = (Scrollable) f.panel.scroll.getViewport().getView();
                assertTrue(content.getScrollableTracksViewportWidth());
                assertFalse(content.getScrollableTracksViewportHeight());
                assertEquals(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER, f.panel.scroll.getHorizontalScrollBarPolicy());
                assertTrue(f.panel.scroll.getVerticalScrollBar().isVisible());
                var refreshBounds = SwingUtilities.convertRectangle(f.panel.refresh.getParent(), f.panel.refresh.getBounds(), f.panel);
                assertTrue(refreshBounds.x >= 0 && refreshBounds.x + refreshBounds.width <= f.panel.getWidth(),
                        "Refresh stays inside the header when shrinking a previously wider window");
                var titleBounds = SwingUtilities.convertRectangle(f.panel.title.getParent(), f.panel.title.getBounds(), f.panel);
                assertTrue(refreshBounds.x >= titleBounds.x + titleBounds.width,
                        "Refresh and the title occupy separate header regions");
                for (var card : f.panel.cards) {
                    assertTrue(card.getWidth() > 0);
                    assertTrue(card.getHeight() > 100);
                    assertTrue(card.getWidth() <= f.panel.scroll.getViewport().getWidth(),
                            "row width " + card.getWidth() + " exceeds viewport " + f.panel.scroll.getViewport().getWidth()
                                    + " at window width " + width);
                    for (var button : card.actions) {
                        var bounds = SwingUtilities.convertRectangle(button.getParent(), button.getBounds(), card);
                        assertTrue(bounds.x >= 0 && bounds.x + bounds.width <= card.getWidth(), "actions fit the row");
                    }
                }
            }
            // An offscreen rendering artifact supports visual review without opening a window.
            var image = new BufferedImage(1100, 700, BufferedImage.TYPE_INT_RGB);
            var graphics = image.createGraphics();
            try { f.panel.printAll(graphics); } finally { graphics.dispose(); }
            try {
                Files.createDirectories(Path.of("target"));
                ImageIO.write(image, "png", Path.of("target/member-courses-preview-" + language + ".png").toFile());
            } catch (java.io.IOException error) { throw new IllegalStateException(error); }
        });
    }

    private static MemberCourseSummary row(long id, CourseParticipation participation, int places, boolean active) {
        return new MemberCourseSummary(id, "Course " + id, 1, "Gym", 1, "Alex Smith",
                LocalDate.of(2026, 11, 28), LocalDate.of(2027, 2, 28), EnumSet.of(DayOfWeek.WEDNESDAY, DayOfWeek.MONDAY),
                LocalTime.of(9, 0), 2, 2850, 10, places, active, participation,
                participation == CourseParticipation.WAITING ? OptionalInt.of(2) : OptionalInt.empty());
    }

    private static List<String> labels(MemberCourseCardPanel card) { return card.actions.stream().map(JButton::getText).toList(); }

    private static String text(Component component) {
        String own = component instanceof javax.swing.text.JTextComponent field ? field.getText() : "";
        if (component instanceof Container container)
            for (Component child : container.getComponents()) own += "\n" + text(child);
        return own;
    }

    private static void layout(Container container) {
        container.doLayout();
        for (Component child : container.getComponents()) if (child instanceof Container nested) layout(nested);
    }

    private static void edt(Runnable operation) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var previous = Messages.locale();
            try { Messages.setLocale(Locale.ENGLISH); operation.run(); }
            finally { Messages.setLocale(previous); }
        });
    }

    private static void login(Session session, long member) {
        session.login(Principal.fromMember(new User(member, 1, member, "member" + member, User.Role.MEMBER), member));
    }

    private static final class Fixture {
        final Session session = new Session();
        final Stub service = new Stub();
        final Tasks tasks = new Tasks();
        final MemberCoursesPanel panel = new MemberCoursesPanel();
        final MemberCoursesController controller;
        Fixture() {
            login(session, 7);
            controller = new MemberCoursesController(service, session, panel, tasks);
        }
        void load(List<MemberCourseSummary> rows) { service.rows = rows; tasks.complete(); }
    }

    private static final class Tasks implements MemberCoursesController.Tasks {
        final List<Job<?>> jobs = new ArrayList<>();
        @Override public <T> void run(Callable<T> operation, BiConsumer<T, Exception> completed) {
            jobs.add(new Job<>(operation, completed));
        }
        Job<?> take() { return jobs.remove(0); }
        void complete() { var job = take(); job.run(); job.finish(); }
        void all() { int limit = 20; while (!jobs.isEmpty() && limit-- > 0) complete(); assertTrue(jobs.isEmpty()); }
    }

    private static final class Job<T> {
        final Callable<T> operation;
        final BiConsumer<T, Exception> completion;
        T result;
        Exception error;
        Job(Callable<T> operation, BiConsumer<T, Exception> completion) { this.operation = operation; this.completion = completion; }
        void run() { try { result = operation.call(); } catch (Exception failure) { error = failure; } }
        void finish() { completion.accept(result, error); }
    }

    private static final class Stub implements CourseEnrollmentService {
        List<MemberCourseSummary> rows = List.of();
        List<MemberCourseSummary> after;
        final List<String> calls = new ArrayList<>();
        Exception actionFailure;
        Exception listFailure;
        int lists;
        @Override public List<MemberCourseSummary> listAvailable(long memberId) throws BusinessException {
            assertEquals(7, memberId);
            lists++;
            fail(listFailure);
            return rows;
        }
        @Override public MemberCourseSummary signUp(long member, long course) throws BusinessException { return action(Action.SIGN_UP, member, course); }
        @Override public MemberCourseSummary joinWaitingList(long member, long course) throws BusinessException { return action(Action.JOIN_WAITING_LIST, member, course); }
        @Override public MemberCourseSummary quit(long member, long course) throws BusinessException { return action(Action.QUIT, member, course); }
        private MemberCourseSummary action(Action action, long member, long course) throws BusinessException {
            calls.add(action + ":" + member + ":" + course);
            if (after != null) rows = after;
            fail(actionFailure);
            return rows.stream().filter(row -> row.courseId() == course).findFirst().orElseThrow();
        }
        private static void fail(Exception error) throws BusinessException {
            if (error instanceof BusinessException business) throw business;
            if (error instanceof RuntimeException runtime) throw runtime;
            if (error != null) throw new IllegalStateException(error);
        }
    }
}
