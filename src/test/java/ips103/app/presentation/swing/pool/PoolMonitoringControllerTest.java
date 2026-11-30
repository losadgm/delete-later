package ips103.app.presentation.swing.pool;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Component;
import java.awt.Container;
import java.awt.event.FocusEvent;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.IntStream;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Facility;
import ips103.app.domain.entity.PoolMeasurement;
import ips103.app.domain.entity.User;
import ips103.app.domain.entity.User.Role;
import ips103.app.domain.value.FacilityType;
import ips103.app.domain.value.PoolReadings;
import ips103.app.persistence.memory.InMemoryCommandExecutor;
import ips103.app.persistence.memory.InMemoryUnitOfWork;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.auth.session.Principal;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.exceptions.UnexpectedException;
import ips103.app.service.pool.PoolMonitoringService;

class PoolMonitoringControllerTest {
    @AfterEach
    void resetLanguage() throws Exception {
        SwingUtilities.invokeAndWait(() -> Messages.setLocale(Locale.ENGLISH));
    }

    @Test
    void opensWithFiveBlankTextFieldsAndDoneCancelButtonsWithoutPopups() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var fixture = new Fixture();
            assertEquals(5, components(fixture.form).stream().filter(JTextField.class::isInstance).count());
            assertTrue(fixture.form.texts().values().stream().allMatch(String::isEmpty));
            assertEquals(List.of("Done", "Cancel"), components(fixture.form).stream()
                    .filter(JButton.class::isInstance).map(JButton.class::cast).map(JButton::getText).toList());
            assertTrue(fixture.popups.isEmpty());
            assertEquals(0, fixture.service.saves);
        });
    }

    @Test
    void enterImmediatelyReportsMistakenValueAndRequestsCorrectionWithoutSaving() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var fixture = new Fixture();
            var ph = field(fixture.form, "ph");
            ph.setText("abc");
            assertTrue(fixture.popups.isEmpty(), "Do not interrupt intermediate keystrokes");
            ph.postActionEvent();
            assertEquals(1, fixture.popups.size());
            assertTrue(fixture.popups.get(0).contains("pH:"));
            assertTrue(fixture.popups.get(0).contains("Please reenter"));
            assertEquals("abc", ph.getText());
            assertEquals("abc", ph.getSelectedText());
            assertEquals(0, fixture.service.saves);
        });
    }

    @Test
    void leavingAnEditedFieldValidatesAfterFocusTransfer() throws Exception {
        var fixture = new AtomicReference<Fixture>();
        SwingUtilities.invokeAndWait(() -> {
            var f = new Fixture();
            fixture.set(f);
            var ph = field(f.form, "ph");
            ph.setText("15");
            var event = new FocusEvent(ph, FocusEvent.FOCUS_LOST, false, field(f.form, "freeChlorine"));
            for (var listener : ph.getFocusListeners())
                listener.focusLost(event);
        });
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(1, fixture.get().popups.size());
            assertEquals(0, fixture.get().service.saves);
        });
    }

    @Test
    void cancelDiscardsInvalidDraftAndSuppressesQueuedFocusValidation() throws Exception {
        var fixture = new AtomicReference<Fixture>();
        SwingUtilities.invokeAndWait(() -> {
            var f = new Fixture();
            fixture.set(f);
            var ph = field(f.form, "ph");
            ph.setText("invalid");
            var event = new FocusEvent(ph, FocusEvent.FOCUS_LOST, false, field(f.form, "freeChlorine"));
            for (var listener : ph.getFocusListeners())
                listener.focusLost(event);
            button(f.form, "cancel").doClick();
            assertEquals(1, f.closed);
        });
        SwingUtilities.invokeAndWait(() -> {
            assertTrue(fixture.get().popups.isEmpty());
            assertEquals(0, fixture.get().service.saves);
        });
    }

    @Test
    void doneValidatesAllFieldsWithOnePopupAndDoesNotSavePartialReadings() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var fixture = new Fixture();
            field(fixture.form, "ph").setText("10"); // Concerning, but the other fields are missing.
            button(fixture.form, "done").doClick();
            assertEquals(1, fixture.popups.size());
            assertTrue(fixture.popups.get(0).contains("Free chlorine"));
            assertTrue(fixture.popups.get(0).contains("Calcium hardness"));
            assertEquals(4, labels(fixture.form).stream().filter("Enter a reading."::equals).count());
            assertTrue(labels(fixture.form).contains("Outside range: 6.0 to 9.0"));
            assertEquals(0, fixture.service.saves);
        });
    }

    @Test
    void focusTransferToDoneOrCancelDoesNotOpenAnExtraPopup() throws Exception {
        var fixture = new AtomicReference<Fixture>();
        SwingUtilities.invokeAndWait(() -> {
            var f = new Fixture();
            fixture.set(f);
            var ph = field(f.form, "ph");
            ph.setText("invalid");
            for (String action : List.of("done", "cancel")) {
                var event = new FocusEvent(ph, FocusEvent.FOCUS_LOST, false, button(f.form, action));
                for (var listener : ph.getFocusListeners())
                    listener.focusLost(event);
            }
            button(f.form, "done").doClick();
            assertEquals(1, f.popups.size());
            button(f.form, "cancel").doClick();
        });
        SwingUtilities.invokeAndWait(() -> assertEquals(1, fixture.get().popups.size()));
    }

    @Test
    void concerningReadingsShowWarningsAndSaveWithoutMistakenInputPopup() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var fixture = new Fixture();
            fixture.fill();
            field(fixture.form, "ph").setText("10");
            field(fixture.form, "ph").postActionEvent();
            assertTrue(fixture.popups.isEmpty());
            assertTrue(labels(fixture.form).contains("Outside range: 6.0 to 9.0"));
            assertEquals(0, fixture.work.forTickets().count(), "Field edits never create tickets");
            button(fixture.form, "done").doClick();
            assertEquals(1, fixture.service.saves);
            assertEquals(1, fixture.closed);
            assertEquals(1, fixture.refreshed);
            assertEquals(1, fixture.work.forTickets().count(), "Done automatically reports concerning readings");
            try {
                var saved = fixture.root.poolMonitoring.latestMeasurement(fixture.pool.getId()).orElseThrow();
                assertEquals(new BigDecimal("10"), saved.readings().ph());
            } catch (BusinessException error) {
                throw new AssertionError(error);
            }
        });
    }

    @Test
    void preventsReentrantAndRepeatedSubmissionsAndKeepsExactCommaDecimals() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var fixture = new Fixture();
            fixture.fill();
            field(fixture.form, "ph").setText("7,200");
            field(fixture.form, "freeChlorine").setText("4.99999999999999999999999");
            fixture.service.duringSave = () -> button(fixture.form, "done").doClick();
            button(fixture.form, "done").doClick();
            button(fixture.form, "done").doClick();
            assertEquals(1, fixture.service.saves);
            try {
                var readings = fixture.root.poolMonitoring.latestMeasurement(fixture.pool.getId()).orElseThrow().readings();
                assertEquals(new BigDecimal("7.200"), readings.ph());
                assertTrue(readings.concerningParameters().isEmpty());
            } catch (BusinessException error) {
                throw new AssertionError(error);
            }
        });
    }

    @Test
    void storageFailureRetainsDraftAndAllowsRetryOrCancel() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var fixture = new Fixture();
            fixture.fill();
            fixture.service.failSave = true;
            button(fixture.form, "done").doClick();
            assertEquals(0, fixture.closed);
            assertEquals("7.2", field(fixture.form, "ph").getText());
            assertTrue(button(fixture.form, "done").isEnabled());
            assertTrue(labels(fixture.form).contains(Messages.text("pool.error.save")));
            fixture.service.failSave = false;
            button(fixture.form, "done").doClick();
            assertEquals(1, fixture.closed);
            assertEquals(1, fixture.refreshed);
        });
    }

    @Test
    void switchingTheSessionPreventsSavingADraftAsAnotherEmployee() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var fixture = new Fixture();
            fixture.fill();
            fixture.root.session.logout();
            button(fixture.form, "done").doClick();
            assertTrue(labels(fixture.form).contains(Messages.text("denied.ANOTHER_SUBJECT")));
            assertEquals(0, fixture.service.saves);
            button(fixture.form, "cancel").doClick();
            assertEquals(1, fixture.closed);
        });
    }

    @Test
    void popupFocusEventsCannotRecursivelyOpenAnotherPopup() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var fixture = new Fixture();
            var form = new PoolFormPanel("Pool");
            var popups = new ArrayList<String>();
            new PoolFormController(fixture.service, fixture.root.session, fixture.pool.getId(), form, message -> {
                popups.add(message);
                field(form, "ph").postActionEvent();
            }, () -> { }, () -> { });
            field(form, "ph").setText("invalid");
            field(form, "ph").postActionEvent();
            assertEquals(1, popups.size());
        });
    }

    @Test
    void listShowsLatestStatusesRefreshesAfterSavingAndClearsDataOnLogout() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var fixture = new Fixture();
            var other = fixture.pool("Pool 2");
            var unmeasured = fixture.pool("Pool 3");
            try {
                fixture.root.poolMonitoring.recordMeasurement(fixture.pool.getId(),
                        new PoolReadings(new BigDecimal("10"), BigDecimal.ONE, new BigDecimal("100"),
                                new BigDecimal("40"), new BigDecimal("200")));
                fixture.root.poolMonitoring.recordMeasurement(other.getId(),
                        new PoolReadings(new BigDecimal("7"), BigDecimal.ONE, new BigDecimal("100"),
                                new BigDecimal("40"), new BigDecimal("200")));
            } catch (BusinessException error) {
                throw new AssertionError(error);
            }
            var list = new PoolListPanel();
            var opened = new ArrayList<Long>();
            var controller = new PoolListController(fixture.service, list, (pool, refresh) -> opened.add(pool.id()));
            controller.refresh();
            assertTrue(labels(list).containsAll(List.of("Attention needed", "Within range", "Not yet measured")));
            button(list, "monitor-" + unmeasured.getId()).doClick();
            assertEquals(List.of(unmeasured.getId()), opened);
            fixture.root.session.logout();
            controller.refresh();
            assertTrue(components(list).stream().filter(JButton.class::isInstance)
                    .noneMatch(component -> component.getName() != null && component.getName().startsWith("monitor-")));
            assertTrue(labels(list).contains(Messages.text("denied.NO_SESSION")));
        });
    }

    @Test
    void translatesLabelsWarningsAndPoolNamesWithoutLosingDraft() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var fixture = new Fixture();
            fixture.fill();
            field(fixture.form, "ph").setText("10,0");
            field(fixture.form, "ph").postActionEvent();
            Messages.setLocale(Locale.forLanguageTag("es"));
            fixture.form.retranslate();
            assertEquals("10,0", field(fixture.form, "ph").getText());
            assertTrue(labels(fixture.form).contains("Fuera de los límites: 6,0 a 9,0"));
            assertTrue(labels(fixture.form).contains("Cloro libre (ppm)"));
            assertEquals("Guardar", button(fixture.form, "done").getText());
            var list = new PoolListPanel();
            list.setPools(List.of(new PoolListPanel.PoolRow(1, "Swimming pool", PoolListPanel.Status.UNMEASURED)));
            assertTrue(labels(list).containsAll(List.of("Piscina", "Sin mediciones")));
        });
    }

    @Test
    void completedFormRefreshesItsParentListFromTheSavedMeasurement() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var fixture = new Fixture();
            var list = new PoolListPanel();
            var controller = new PoolListController(fixture.service, list, (pool, refresh) -> {
                var form = new PoolFormPanel(pool.name());
                new PoolFormController(fixture.service, fixture.root.session, pool.id(), form,
                        fixture.popups::add, () -> { }, refresh);
                field(form, "ph").setText("10");
                field(form, "freeChlorine").setText("1");
                field(form, "alkalinity").setText("100");
                field(form, "cyanuricAcid").setText("40");
                field(form, "calciumHardness").setText("200");
                button(form, "done").doClick();
            });
            controller.refresh();
            assertTrue(labels(list).contains("Not yet measured"));
            button(list, "monitor-" + fixture.pool.getId()).doClick();
            assertTrue(labels(list).contains("Attention needed"));
            assertFalse(labels(list).contains("Not yet measured"));
            assertEquals(1, fixture.service.saves);
        });
    }

    @Test
    void loadFailureShowsTranslatedErrorWithoutClaimingTheClubHasNoPools() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var fixture = new Fixture();
            var list = new PoolListPanel();
            var controller = new PoolListController(fixture.service, list, (pool, refresh) -> { });
            controller.refresh();
            fixture.service.failLoad = true;
            controller.refresh();
            assertTrue(labels(list).contains(Messages.text("pool.error.load")));
            assertFalse(labels(list).contains(Messages.text("pool.list.empty")));
            Messages.setLocale(Locale.forLanguageTag("es"));
            list.retranslate();
            assertTrue(labels(list).contains(Messages.text("pool.error.load")));
            fixture.service.failLoad = false;
            controller.refresh();
            assertFalse(labels(list).contains(Messages.text("pool.error.load")));
        });
    }

    @Test
    void staleMonitorButtonCannotOpenAPoolReassignedToAnotherTeam() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var fixture = new Fixture();
            var list = new PoolListPanel();
            var opened = new ArrayList<Long>();
            var controller = new PoolListController(fixture.service, list, (pool, refresh) -> opened.add(pool.id()));
            controller.refresh();
            var monitor = button(list, "monitor-" + fixture.pool.getId());
            var pool = fixture.work.forFacilities().findById(fixture.pool.getId()).orElseThrow();
            pool.setWorkTeamId(fixture.work.forWorkTeams().create("Other pool team"));
            fixture.work.forFacilities().updateTeam(pool);
            monitor.doClick();
            assertTrue(opened.isEmpty());
            assertTrue(labels(list).contains(Messages.text("denied.ANOTHER_TEAM")));
            assertFalse(labels(list).contains(fixture.pool.getName()));
            assertEquals(0, fixture.work.forTickets().count());
        });
    }

    @Test
    void longPoolListsScrollToTheLastMonitorButton() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var panel = new PoolListPanel();
            panel.setPools(IntStream.rangeClosed(1, 40).mapToObj(id ->
                    new PoolListPanel.PoolRow(id, "Pool " + id, PoolListPanel.Status.UNMEASURED)).toList());
            panel.setSize(780, 400);
            layout(panel);
            layout(panel);
            var scroll = components(panel).stream().filter(JScrollPane.class::isInstance)
                    .map(JScrollPane.class::cast).findFirst().orElseThrow();
            assertTrue(scroll.getVerticalScrollBar().isVisible());
            var last = button(panel, "monitor-40");
            last.scrollRectToVisible(new java.awt.Rectangle(0, 0, last.getWidth(), last.getHeight()));
            assertTrue(scroll.getViewport().getViewPosition().y > 0);
        });
    }

    @Test
    void packedFormContentKeepsAllFieldsAndActionsReachableInBothLanguages() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            for (String language : List.of("en", "es")) {
                Messages.setLocale(Locale.forLanguageTag(language));
                var panel = new PoolFormPanel("Swimming pool");
                var checks = new PoolFormModel().checkAll(java.util.Map.of());
                checks.forEach(panel::showCheck);
                panel.showStatus("pool.error.save");
                panel.setSize(940, panel.getPreferredSize().height);
                layout(panel);
                layout(panel);
                var content = new java.awt.Rectangle(0, 0, panel.getWidth(), panel.getHeight());
                for (Component component : components(panel)) {
                    if (component instanceof JTextField || component instanceof JButton) {
                        var bounds = SwingUtilities.convertRectangle(component.getParent(), component.getBounds(), panel);
                        assertTrue(content.contains(bounds), component.getName() + " must fit within the packed form");
                        assertTrue(bounds.width > 0 && bounds.height > 0);
                    }
                }
                assertTrue(button(panel, "done").getX() > field(panel, "ph").getX(),
                        "The action row must stay on the right");
            }
        });
    }

    private static JTextField field(Container panel, String name) {
        return components(panel).stream().filter(JTextField.class::isInstance).map(JTextField.class::cast)
                .filter(field -> name.equals(field.getName())).findFirst().orElseThrow();
    }

    private static JButton button(Container panel, String name) {
        return components(panel).stream().filter(JButton.class::isInstance).map(JButton.class::cast)
                .filter(button -> name.equals(button.getName())).findFirst().orElseThrow();
    }

    private static List<String> labels(Container panel) {
        return components(panel).stream().filter(JLabel.class::isInstance).map(JLabel.class::cast)
                .map(JLabel::getText).toList();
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

    private static void layout(Container container) {
        container.doLayout();
        for (Component component : container.getComponents())
            if (component instanceof Container child)
                layout(child);
    }

    private static final class Fixture {
        final InMemoryUnitOfWork work = new InMemoryUnitOfWork();
        final long team = work.forWorkTeams().create("Pool team");
        final CompositionRoot root = new CompositionRoot(new InMemoryCommandExecutor(work));
        final Facility pool;
        final PoolFormPanel form;
        final RecordingService service;
        final List<String> popups = new ArrayList<>();
        int closed;
        int refreshed;

        Fixture() {
            Messages.setLocale(Locale.ENGLISH);
            var employee = work.forEmployees().save(new Employee(0, 0, "22222222J", "Ada", "Employee",
                    "ada@example.com", "Street 1", "", 0, team, true, 0, 0));
            root.session.login(Principal.fromEmployee(new User(1, 1, employee.getPersonId(), "ada", Role.OPERATOR), employee.getId()));
            pool = pool("Pool 1");
            form = new PoolFormPanel(pool.getName());
            service = new RecordingService(root.poolMonitoring);
            new PoolFormController(service, root.session, pool.getId(), form, popups::add, () -> closed++, () -> refreshed++);
        }

        Facility pool(String name) {
            var facility = new Facility();
            facility.setName(name);
            facility.setType(FacilityType.POOL);
            facility.setWorkTeamId(team);
            return work.forFacilities().add(facility);
        }

        void fill() {
            field(form, "ph").setText("7.2");
            field(form, "freeChlorine").setText("1");
            field(form, "alkalinity").setText("100");
            field(form, "cyanuricAcid").setText("40");
            field(form, "calciumHardness").setText("200");
        }
    }

    private static final class RecordingService implements PoolMonitoringService {
        private final PoolMonitoringService delegate;
        int saves;
        boolean failSave;
        boolean failLoad;
        Runnable duringSave = () -> { };

        RecordingService(PoolMonitoringService delegate) { this.delegate = delegate; }

        @Override public List<Facility> listPools() throws BusinessException {
            if (failLoad)
                throw new UnexpectedException("Simulated load failure");
            return delegate.listPools();
        }
        @Override public Optional<PoolMeasurement> latestMeasurement(long poolId) throws BusinessException {
            return delegate.latestMeasurement(poolId);
        }
        @Override public PoolMeasurement recordMeasurement(long poolId, PoolReadings readings) throws BusinessException {
            saves++;
            duringSave.run();
            if (failSave)
                throw new UnexpectedException("Simulated storage failure");
            return delegate.recordMeasurement(poolId, readings);
        }
    }
}
