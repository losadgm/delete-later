package ips103.app.presentation.swing.requests.review;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Component;
import java.awt.Container;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.IntStream;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.LeaveRequest;
import ips103.app.domain.entity.User;
import ips103.app.domain.entity.User.Role;
import ips103.app.domain.value.LeaveRequestStatus;
import ips103.app.domain.value.LeaveRequestType;
import ips103.app.persistence.memory.InMemoryCommandExecutor;
import ips103.app.persistence.memory.InMemoryUnitOfWork;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.auth.session.Principal;
import ips103.app.service.exceptions.UnexpectedException;
import ips103.app.service.timeoff.TimeOffReviewService;

class TimeOffReviewControllerTest {
    @AfterEach
    void resetLanguage() throws Exception {
        SwingUtilities.invokeAndWait(() -> Messages.setLocale(Locale.ENGLISH));
    }

    @Test
    void sortsUnorderedEntriesOnInitialLoadAndEveryReload() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var panel = new TimeOffReviewPanel();
            var pendingNewest = new LeaveRequest(4, 1, 1, LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 1),
                    LeaveRequestStatus.PENDING, LeaveRequestType.PERSONAL, "Ada", "Employee");
            var grantedOldest = new LeaveRequest(1, 2, 1, LocalDate.of(2030, 1, 1), LocalDate.of(2030, 1, 1),
                    LeaveRequestStatus.APPROVED, LeaveRequestType.PERSONAL, "Ada", "Employee");
            var deniedNewest = new LeaveRequest(3, 2, 1, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 1),
                    LeaveRequestStatus.DENIED, LeaveRequestType.PERSONAL, "Ada", "Employee");
            var pendingOldest = new LeaveRequest(2, 1, 1, LocalDate.of(2029, 1, 1), LocalDate.of(2029, 1, 1),
                    LeaveRequestStatus.PENDING, LeaveRequestType.PERSONAL, "Ada", "Employee");
            var expected = List.of("01/01/2027", "01/01/2029", "01/01/2026", "01/01/2030");
            panel.setRequests(List.of(pendingNewest, grantedOldest, deniedNewest, pendingOldest));
            assertEquals(expected, labels(panel).stream().filter(text -> text.matches("\\d{2}/\\d{2}/\\d{4}")).toList());
            panel.setRequests(List.of(pendingOldest, deniedNewest, grantedOldest, pendingNewest));
            assertEquals(expected, labels(panel).stream().filter(text -> text.matches("\\d{2}/\\d{2}/\\d{4}")).toList());
            assertEquals(2, buttons(panel, "Grant").size());
        });
    }

    @Test
    void listFillsTheWindowWhenTheErrorMessageIsHiddenOrVisible() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var fixture = new Fixture();
            fixture.panel.setSize(1050, 560);
            fixture.panel.doLayout();
            var scroll = components(fixture.panel).stream().filter(JScrollPane.class::isInstance)
                    .map(JScrollPane.class::cast).findFirst().orElseThrow();
            assertTrue(scroll.getHeight() > 400);
            fixture.panel.showFailure("review.error.load");
            fixture.panel.doLayout();
            assertTrue(scroll.getHeight() > 400);
        });
    }

    @Test
    void longQueuesScrollToTheLastEmployeesActions() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var panel = new TimeOffReviewPanel();
            var requests = IntStream.rangeClosed(1, 40).mapToObj(id -> new LeaveRequest(id, 1, id,
                    LocalDate.of(2027, 3, 2), LocalDate.of(2027, 3, 2), LeaveRequestStatus.PENDING,
                    LeaveRequestType.PERSONAL, "Employee " + id, "Surname")).toList();
            panel.setRequests(requests);
            panel.setSize(900, 400);
            layout(panel);
            layout(panel);
            var scroll = components(panel).stream().filter(JScrollPane.class::isInstance)
                    .map(JScrollPane.class::cast).findFirst().orElseThrow();
            assertTrue(scroll.getVerticalScrollBar().isVisible());
            var last = buttons(panel, "Deny").get(39);
            last.scrollRectToVisible(new java.awt.Rectangle(0, 0, last.getWidth(), last.getHeight()));
            assertTrue(scroll.getViewport().getViewPosition().y > 0);
            var bounds = SwingUtilities.convertRectangle(last.getParent(), last.getBounds(), scroll.getViewport().getView());
            assertTrue(scroll.getViewport().getViewRect().contains(bounds), "Last employee's Deny button must be reachable");
            var updated = new ArrayList<LeaveRequest>();
            updated.add(new LeaveRequest(41, 1, 41, LocalDate.of(2020, 1, 1), LocalDate.of(2020, 1, 1),
                    LeaveRequestStatus.PENDING, LeaveRequestType.PERSONAL, "New employee", "Surname"));
            updated.addAll(requests);
            panel.setRequests(updated);
            layout(panel);
            assertEquals(0, scroll.getViewport().getViewPosition().y, "New requests must be visible at the top");
        });
    }

    private static void layout(Container container) {
        container.doLayout();
        for (Component component : container.getComponents())
            if (component instanceof Container child)
                layout(child);
    }

    @Test
    void rendersWireframeFieldsAndDecisionsRetainEmployeeHistory() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var fixture = new Fixture();
            var panel = fixture.panel;
            assertTrue(labels(panel).containsAll(List.of("Ada", "Employee", "P", "V",
                    "02/03/2027", "04/05/2027 - 11/05/2027")));
            assertEquals(2, buttons(panel, "Grant").size());
            assertEquals(2, buttons(panel, "Deny").size());
            buttons(panel, "Grant").get(0).doClick();
            assertEquals(1, buttons(panel, "Grant").size());
            buttons(panel, "Deny").get(0).doClick();
            assertTrue(buttons(panel, "Grant").isEmpty());
            assertTrue(labels(panel).containsAll(List.of("Granted", "Denied", "Ada", "Employee")));
            assertEquals(2, labels(panel).stream().filter("Ada"::equals).count());
            var history = fixture.work.forLeaveRequests().findByEmployee(fixture.employee.getId());
            assertEquals(2, history.size());
            assertEquals(LeaveRequestStatus.APPROVED, history.get(0).getStatus());
            assertEquals(LeaveRequestStatus.DENIED, history.get(1).getStatus());
        });
    }

    @Test
    void staleDecisionReloadsQueueAndShowsTranslatedConflict() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var fixture = new Fixture();
            fixture.work.forLeaveRequests().decidePending(fixture.personal.getId(), 1, LeaveRequestStatus.DENIED);
            buttons(fixture.panel, "Grant").get(1).doClick();
            assertEquals(1, buttons(fixture.panel, "Grant").size());
            assertTrue(labels(fixture.panel).contains(Messages.text("validation.timeOff.request.missing")));
        });
    }

    @Test
    void refreshAfterLogoutClearsPrivateRowsAndDecisionButtons() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var fixture = new Fixture();
            fixture.root.session.logout();
            fixture.controller.refresh();
            assertTrue(buttons(fixture.panel, "Grant").isEmpty());
            assertFalse(labels(fixture.panel).contains("Ada"));
            assertFalse(labels(fixture.panel).contains("No PTO requests"));
        });
    }

    @Test
    void switchingLanguagesKeepsRowsAndActionsWorking() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var fixture = new Fixture();
            Messages.setLocale(Locale.forLanguageTag("es"));
            fixture.panel.retranslate();
            assertTrue(labels(fixture.panel).contains("Solicitudes de permisos"));
            assertEquals(2, buttons(fixture.panel, "Conceder").size());
            buttons(fixture.panel, "Denegar").get(0).doClick();
            assertEquals(1, buttons(fixture.panel, "Conceder").size());
            buttons(fixture.panel, "Conceder").get(0).doClick();
            assertTrue(labels(fixture.panel).containsAll(List.of("Concedido", "Denegado", "Ada")));
            assertTrue(buttons(fixture.panel, "Conceder").isEmpty());
        });
    }

    @Test
    void persistenceFailuresKeepRowsAndDoNotReportAnEmptyQueue() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var panel = new TimeOffReviewPanel();
            var request = new LeaveRequest(1, 1, 1, LocalDate.of(2027, 3, 2),
                    LocalDate.of(2027, 3, 2), LeaveRequestStatus.PENDING, LeaveRequestType.PERSONAL, "Ada", "Employee");
            var service = new TimeOffReviewService() {
                @Override
                public List<LeaveRequest> requests() {
                    throw new UnexpectedException("Database unavailable");
                }

                @Override
                public List<LeaveRequest> previewGrant(long id, int version) {
                    throw new UnexpectedException("Database unavailable");
                }

                @Override
                public void grantRequest(long id, int version) {
                    throw new UnexpectedException("Database unavailable");
                }

                @Override
                public void grantRequest(long id, int version, List<LeaveRequest> conflicts) {
                    throw new UnexpectedException("Database unavailable");
                }

                @Override
                public void denyRequest(long id, int version) {
                    throw new UnexpectedException("Database unavailable");
                }
            };
            var controller = new TimeOffReviewController(service, panel);
            panel.setRequests(List.of(request));
            buttons(panel, "Grant").get(0).doClick();
            assertEquals(1, buttons(panel, "Grant").size());
            assertTrue(labels(panel).contains(Messages.text("review.error.save")));
            buttons(panel, "Deny").get(0).doClick();
            assertEquals(1, buttons(panel, "Deny").size());
            controller.refresh();
            assertTrue(labels(panel).contains(Messages.text("review.error.load")));
            assertFalse(labels(panel).contains(Messages.text("review.empty")));
            panel.setRequests(List.of());
            controller.refresh();
            assertFalse(labels(panel).contains(Messages.text("review.empty")));
        });
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(booleans = { false, true })
    void conflictingGrantCanBeReconsideredOrConfirmed(boolean confirm) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var fixture = new Fixture();
            var teammate = fixture.work.forEmployees().findByNif("33333333P").orElseThrow();
            var competing = fixture.work.forLeaveRequests().save(new LeaveRequest(0, 0, teammate.getId(),
                    fixture.personal.getStartDate(), fixture.personal.getEndDate(),
                    LeaveRequestStatus.PENDING, LeaveRequestType.VACATION));
            var calls = new java.util.concurrent.atomic.AtomicInteger();
            var controller = new TimeOffReviewController(fixture.root.timeOffReviews, fixture.panel,
                    (selected, conflicts) -> {
                        calls.incrementAndGet();
                        assertEquals(competing.getId(), selected.getId());
                        assertEquals(List.of(fixture.personal.getId()), conflicts.stream().map(LeaveRequest::getId).toList());
                        return confirm;
                    });
            controller.refresh();
            buttons(fixture.panel, "Grant").get(0).doClick();
            assertEquals(1, calls.get());
            var stored = fixture.work.forLeaveRequests().findByEmployee(teammate.getId()).get(0);
            assertEquals(confirm ? LeaveRequestStatus.APPROVED : LeaveRequestStatus.PENDING, stored.getStatus());
            var personal = fixture.work.forLeaveRequests().findByEmployee(fixture.employee.getId()).stream()
                    .filter(r -> r.getId() == fixture.personal.getId()).findFirst().orElseThrow();
            assertEquals(confirm ? LeaveRequestStatus.DENIED : LeaveRequestStatus.PENDING, personal.getStatus());
            assertEquals(confirm ? 1 : 3, buttons(fixture.panel, "Grant").size());
        });
    }

    private static List<String> labels(Container container) {
        return components(container).stream().filter(JLabel.class::isInstance)
                .map(JLabel.class::cast).filter(Component::isVisible).map(JLabel::getText).toList();
    }

    private static List<JButton> buttons(Container container, String text) {
        return components(container).stream().filter(JButton.class::isInstance).map(JButton.class::cast)
                .filter(button -> button.getText().equals(text)).toList();
    }

    private static List<Component> components(Container container) {
        var result = new ArrayList<Component>();
        for (Component component : container.getComponents()) {
            result.add(component);
            if (component instanceof Container child)
                result.addAll(components(child));
        }
        return result;
    }

    private static final class Fixture {
        final InMemoryUnitOfWork work = new InMemoryUnitOfWork();
        final CompositionRoot root = new CompositionRoot(new InMemoryCommandExecutor(work));
        final TimeOffReviewPanel panel = new TimeOffReviewPanel();
        final Employee employee;
        final LeaveRequest personal;
        final TimeOffReviewController controller;

        Fixture() {
            Messages.setLocale(Locale.ENGLISH);
            var periods = java.util.Arrays.stream(java.time.DayOfWeek.values())
                    .map(day -> new ips103.app.domain.entity.WorkPeriod(0, 0, 0, day,
                            java.time.LocalTime.of(8, 0), java.time.LocalTime.of(16, 0))).toList();
            var schedule = work.forSchedules().save(new ips103.app.domain.entity.Schedule(0, 0,
                    ips103.app.domain.value.WorkdayType.FULL_TIME, periods));
            long team = work.forWorkTeams().create("Review team");
            work.forEmployees().save(new Employee(0, 0, "33333333P", "Grace", "Hopper",
                    "grace@example.com", "Street", "", schedule.getId(), team, true, 0, 0));
            employee = work.forEmployees().save(new Employee(0, 0, "22222222J", "Ada", "Employee",
                    "ada@example.com", "Street 1", "", schedule.getId(), team, true, 0, 0));
            personal = work.forLeaveRequests().save(new LeaveRequest(0, 0, employee.getId(), LocalDate.of(2027, 3, 2),
                    LocalDate.of(2027, 3, 2), LeaveRequestStatus.PENDING, LeaveRequestType.PERSONAL));
            work.forLeaveRequests().save(new LeaveRequest(0, 0, employee.getId(), LocalDate.of(2027, 5, 4),
                    LocalDate.of(2027, 5, 11), LeaveRequestStatus.PENDING, LeaveRequestType.VACATION));
            root.session.login(new Principal(new User(500, 1, 0, "admin", Role.ADMIN), Set.of()));
            controller = new TimeOffReviewController(root.timeOffReviews, panel);
            controller.refresh();
        }
    }
}
