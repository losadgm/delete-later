package ips103.app.presentation.swing.personaldata;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Member;
import ips103.app.domain.entity.Person;
import ips103.app.domain.entity.PersonalDataRequest;
import ips103.app.domain.entity.User;
import ips103.app.domain.entity.User.Role;
import ips103.app.domain.value.MemberCategory;
import ips103.app.domain.value.PersonalDataRight;
import ips103.app.persistence.memory.InMemoryCommandExecutor;
import ips103.app.persistence.memory.InMemoryUnitOfWork;
import ips103.app.presentation.swing.personaldata.Cards.Tone;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.personaldata.PersonalDataRequestService.PendingRequest;
import ips103.app.service.personaldata.PersonalDataService.Correction;

/** The requests the administrator handles over the in-memory adapter, without opening a window. */
class PersonalDataRequestsControllerTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 16);

    private InMemoryUnitOfWork work;
    private CompositionRoot root;
    private Member ana;
    private User admin;

    @BeforeEach
    void setUp() throws BusinessException {
        work = new InMemoryUnitOfWork();
        root = new CompositionRoot(new InMemoryCommandExecutor(work));
        root.clock.set(TODAY.atTime(10, 0), ZoneId.systemDefault());
        ana = member("12345678Z", "Ana");
        User account = work.forUsers().save(new User(0, 0, ana.getPersonId(), "ana", Role.MEMBER));
        root.session.login(root.users.principalOf(account));
        root.personalData.requestErasure(ana.getPersonId(), "ana");
        Employee boss = work.forEmployees().save(employee("33333333P", "Boss"));
        admin = work.forUsers().save(new User(0, 0, boss.getPersonId(), "boss", Role.ADMIN));
        root.session.login(root.users.principalOf(admin));
    }

    @Test
    void showsEachPendingRequestWithWhoAskedForIt() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            PersonalDataRequestsPanel panel = refreshed();

            String pending = texts(panel.sectionCards().get(1));
            assertTrue(pending.contains(Messages.format("personaldata.requests.item", "Ana", "Lopez", "12345678Z")),
                    pending);
            assertTrue(pending.contains("ana") && pending.contains(Messages.text("personaldata.requests.self")),
                    pending);
            assertEquals(1, panel.carryOutButtons().size());
            assertTrue(panel.carryOutButtons().get(0).isEnabled());
        });
    }

    @Test
    void tellsTheDayEachRequestHasToBeAnsweredBy() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            String pending = texts(refreshed().sectionCards().get(1));

            assertTrue(pending.contains(Messages.format("personaldata.requests.answerBy",
                    PersonalDataTexts.date(TODAY.plusMonths(1)))), pending);
        });
    }

    @Test
    void marksARequestCloseToItsDeadlineAndOneThatPassedIt() throws Exception {
        PersonalDataRequest request = PersonalDataRequest.pending(1, PersonalDataRight.ERASE, 1, TODAY.atTime(23, 0), "");
        LocalDate by = TODAY.plusMonths(1);

        SwingUtilities.invokeAndWait(() -> {
            assertEquals(Tone.NEUTRAL, PersonalDataRequestsPanel.deadline(request, TODAY).tone());
            assertEquals(Tone.NEUTRAL, PersonalDataRequestsPanel.deadline(request,
                    by.minusDays(PersonalDataRequestsPanel.CLOSE_TO_DEADLINE_DAYS + 1L)).tone());
            assertEquals(Tone.WARNING, PersonalDataRequestsPanel.deadline(request,
                    by.minusDays(PersonalDataRequestsPanel.CLOSE_TO_DEADLINE_DAYS)).tone());
            assertEquals(Tone.WARNING, PersonalDataRequestsPanel.deadline(request, by).tone());
            assertEquals(Tone.ERROR, PersonalDataRequestsPanel.deadline(request, by.plusDays(1)).tone());
            assertEquals(Messages.format("personaldata.requests.overdue", PersonalDataTexts.date(by)),
                    PersonalDataRequestsPanel.deadline(request, by.plusDays(1)).getText());
        });
    }

    @Test
    void aRequestOnTheLastDayOfAMonthIsAnsweredByTheLastDayOfTheNext() {
        PersonalDataRequest request = PersonalDataRequest.pending(1, PersonalDataRight.ERASE, 1,
                LocalDate.of(2027, 1, 31).atTime(9, 0), "");

        assertEquals(LocalDate.of(2027, 2, 28), request.answerBy());
    }

    @Test
    void saysWhyTheErasureOfSomeoneWhoStillWorksCannotBeCarriedOut() throws Exception {
        work.forEmployees().save(employee(ana.getNif(), ana.getName()));

        SwingUtilities.invokeAndWait(() -> {
            PersonalDataRequestsPanel panel = refreshed();

            assertFalse(panel.carryOutButtons().get(0).isEnabled());
            assertTrue(texts(panel.sectionCards().get(1))
                    .contains(Messages.text("validation.personaldata.erase.activeEmployee")));
        });
    }

    @Test
    void carriesOutTheErasureAndListsWhatIsLeft() throws Exception {
        PendingRequest request = root.personalDataRequests.pending().get(0);
        SwingUtilities.invokeAndWait(() -> {
            PersonalDataRequestsPanel panel = new PersonalDataRequestsPanel();
            PersonalDataRequestsController controller = new PersonalDataRequestsController(root, panel);
            controller.refresh();

            assertTrue(controller.carryOut(request));

            assertTrue(panel.carryOutButtons().isEmpty());
            assertTrue(texts(panel.sectionCards().get(1)).contains(Messages.text("personaldata.requests.empty")));
            assertEquals("", panel.errorText());
        });
        assertTrue(work.forPeople().findById(ana.getPersonId()).orElseThrow().isErased());
    }

    @Test
    void registersTheErasureOfANifAndTellsWhenNobodyHasIt() throws Exception {
        Member carl = member("22222222J", "Carl");

        SwingUtilities.invokeAndWait(() -> {
            PersonalDataRequestsPanel panel = refreshed();
            PersonalDataRequestsController controller = new PersonalDataRequestsController(root, panel);

            controller.register("44444444A");
            assertTrue(panel.hasRegisterError(), "nobody has that NIF");
            assertEquals(1, panel.carryOutButtons().size());

            panel.nifField().setText(carl.getNif());
            controller.register(carl.getNif());
            assertFalse(panel.hasRegisterError());
            assertEquals("", panel.nifField().getText(), "the field is ready for the next one");
            assertEquals(2, panel.carryOutButtons().size());
        });
    }

    @Test
    void savesTheDataOfSomeoneWithoutAnAccountForTheAdministratorToHandOver(@TempDir Path folder) throws Exception {
        Member carl = member("22222222J", "Carl");
        Path target = folder.resolve("carl.zip");

        SwingUtilities.invokeAndWait(() -> {
            PersonalDataRequestsPanel panel = refreshed();
            PersonalDataRequestsController controller = new PersonalDataRequestsController(root, panel);

            assertFalse(controller.download("44444444A", folder.resolve("nobody.zip")));
            assertTrue(panel.hasRegisterError(), "nobody has that NIF");

            panel.nifField().setText(carl.getNif());
            assertTrue(controller.download(carl.getNif(), target));
            assertFalse(panel.hasRegisterError());
            assertEquals("", panel.nifField().getText(), "the field is ready for the next one");
        });
        assertTrue(Files.size(target) > 0);
        assertFalse(Files.exists(folder.resolve("nobody.zip")));
        assertEquals(admin.getPersonId(), work.forPersonalDataRequests().findOfPerson(carl.getPersonId()).get(0)
                .getActedBy(), "the download is recorded as done for the person by the administrator");
    }

    @Test
    void appliesOrTurnsDownAChangeOfNif() throws Exception {
        root.session.login(root.users.principalOf(work.forUsers().findByPersonId(ana.getPersonId()).orElseThrow()));
        Person person = work.forPeople().findById(ana.getPersonId()).orElseThrow();
        root.personalData.correct(ana.getPersonId(), new Correction(person.getVersion(), "87654321X",
                person.getName(), person.getSurname(), person.getEmail(), person.getAddressLine1(), ""));
        root.session.login(root.users.principalOf(admin));
        PendingRequest change = root.personalDataRequests.pending().get(1);

        SwingUtilities.invokeAndWait(() -> {
            PersonalDataRequestsPanel panel = new PersonalDataRequestsPanel();
            PersonalDataRequestsController controller = new PersonalDataRequestsController(root, panel);
            controller.refresh();

            assertEquals(Messages.text("personaldata.requests.apply"), panel.carryOutButtons().get(1).getText());
            assertTrue(texts(panel.sectionCards().get(1))
                    .contains(Messages.format("personaldata.requests.newNif", "87654321X")));

            assertTrue(controller.reject(change));
            assertEquals(1, panel.carryOutButtons().size(), "only the erasure is left");
        });
        assertEquals("12345678Z", work.forPeople().findById(ana.getPersonId()).orElseThrow().getNif());
    }

    private PersonalDataRequestsPanel refreshed() {
        PersonalDataRequestsPanel panel = new PersonalDataRequestsPanel();
        new PersonalDataRequestsController(root, panel).refresh();
        return panel;
    }

    private Member member(String nif, String name) {
        return work.forMembers().save(new Member(0, 0, 0, 0, nif, name, "Lopez", name.toLowerCase() + "@example.com",
                "Street 1", "", true, MemberCategory.STANDARD, false));
    }

    private static Employee employee(String nif, String name) {
        Employee employee = new Employee();
        employee.setNif(nif);
        employee.setName(name);
        employee.setSurname("Lopez");
        employee.setEmail(name.toLowerCase() + "@example.com");
        employee.setAddressLine1("Street 1");
        employee.setActive(true);
        return employee;
    }

    /** Every text and tooltip a component holds, its children included. */
    private static String texts(Component component) {
        List<String> found = new ArrayList<>();
        collect(component, found);
        return String.join("\n", found);
    }

    private static void collect(Component component, List<String> found) {
        if (component instanceof JLabel label && label.getText() != null)
            found.add(label.getText());
        if (component instanceof JTextComponent text)
            found.add(text.getText());
        if (component instanceof JComponent swing && swing.getToolTipText() != null)
            found.add(swing.getToolTipText());
        if (component instanceof Container container)
            for (Component child : container.getComponents())
                collect(child, found);
    }
}
