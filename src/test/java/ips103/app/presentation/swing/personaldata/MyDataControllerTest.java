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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Member;
import ips103.app.domain.entity.Pass;
import ips103.app.domain.entity.Person;
import ips103.app.domain.entity.User;
import ips103.app.domain.entity.User.Role;
import ips103.app.domain.value.MemberCategory;
import ips103.app.persistence.memory.InMemoryCommandExecutor;
import ips103.app.persistence.memory.InMemoryUnitOfWork;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.personaldata.PersonalDataService.Correction;

/** The data of the person signed in over the in-memory adapter, without opening a window. */
class MyDataControllerTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 16);
    private static final Locale SPANISH = Locale.forLanguageTag("es");

    private InMemoryUnitOfWork work;
    private CompositionRoot root;
    private Member ana;

    @BeforeEach
    void setUp() throws BusinessException {
        work = new InMemoryUnitOfWork();
        root = new CompositionRoot(new InMemoryCommandExecutor(work));
        root.clock.set(TODAY.atTime(10, 0), ZoneId.systemDefault());
        ana = work.forMembers().save(new Member(0, 0, 0, 0, "12345678Z", "Ana", "Lopez", "ana@example.com",
                "Street 1", "", true, MemberCategory.STANDARD, false));
        work.forPasses().save(new Pass(0, 0, ana.getId(), 10, 10, TODAY.minusDays(3), null, 900, 1));
        User user = work.forUsers().save(new User(0, 0, ana.getPersonId(), "ana", Role.MEMBER));
        root.session.login(root.users.principalOf(user));
    }

    @AfterEach
    void resetLanguage() throws Exception {
        SwingUtilities.invokeAndWait(() -> Messages.setLocale(Locale.ENGLISH));
    }

    @Test
    void showsEveryBlockOfThePersonWithWhatTheyHold() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            MyDataPanel panel = refreshed(ana.getPersonId());

            assertEquals(9, panel.sectionCards().size(),
                    "who they are, their privacy, the six blocks of a member and the requests, none of an employee");
            String profile = texts(panel.sectionCards().get(0));
            assertTrue(profile.contains("12345678Z") && profile.contains("ana@example.com"), profile);
            assertTrue(texts(panel.sectionCards().get(2)).contains(Messages.format("personaldata.pass", 10,
                    "13/11/2026", 10)), "the pass with its uses");
            assertTrue(texts(panel.sectionCards().get(4)).contains(Messages.text("personaldata.empty")),
                    "no booking yet");
            assertTrue(texts(panel.sectionCards().get(8)).contains(Messages.text("personaldata.request.self")),
                    "the access just made is in the log");
            assertEquals("", panel.errorText());
        });
    }

    @Test
    void writesTheBlocksInTheLanguageChosen() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            MyDataPanel panel = refreshed(ana.getPersonId());

            Messages.setLocale(SPANISH);
            panel.retranslate();

            assertTrue(texts(panel.sectionCards().get(2)).contains("Bonos"), texts(panel.sectionCards().get(2)));
        });
    }

    @Test
    void saysWhyTheDataOfAnotherPersonCannotBeRead() throws Exception {
        Member bea = work.forMembers().save(new Member(0, 0, 0, 0, "11111111H", "Bea", "Ruiz", "bea@example.com",
                "Street 2", "", true, MemberCategory.STANDARD, false));

        SwingUtilities.invokeAndWait(() -> {
            MyDataPanel panel = refreshed(bea.getPersonId());

            assertEquals(Messages.text("denied.ANOTHER_SUBJECT"), panel.errorText());
            assertTrue(panel.sectionCards().isEmpty(), "nothing of another person is shown");
        });
    }

    @Test
    void offersToEraseTheDataOfAMember() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            MyDataPanel panel = refreshed(ana.getPersonId());

            assertTrue(panel.eraseButton().isEnabled());
            assertEquals(Messages.text("personaldata.erase.hint"), panel.eraseButton().getToolTipText());
        });
    }

    @Test
    void saysTheErasureWasAskedForAndOffersItNoMore() throws Exception {
        root.personalData.requestErasure(ana.getPersonId(), "ana");

        SwingUtilities.invokeAndWait(() -> {
            MyDataPanel panel = refreshed(ana.getPersonId());

            assertFalse(panel.eraseButton().isEnabled());
            assertEquals(Messages.text("validation.personaldata.erase.alreadyRequested"),
                    panel.eraseButton().getToolTipText());
            assertEquals(Messages.format("personaldata.erase.pending", "16/11/2026 10:00"),
                    panel.pendingErasureText());
        });
    }

    @Test
    void asksForTheErasureOnlyWithTheUsernameAndStaysSignedIn() throws Exception {
        List<String> errors = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            MyDataController controller = new MyDataController(root, new MyDataPanel(), ana.getPersonId());

            assertFalse(controller.requestErasure("someone", errors::add));
            assertEquals(List.of(Messages.text("validation.personaldata.erase.confirmation")), errors);

            assertTrue(controller.requestErasure("ana", errors::add));
            assertTrue(root.session.principal().isPresent(), "the person keeps using the club");
        });
        assertFalse(work.forPeople().findById(ana.getPersonId()).orElseThrow().isErased());
        assertEquals(1, work.forPersonalDataRequests().findPending().size());
    }

    @Test
    void correctsTheDataAndTellsTheNifAskedFor() throws Exception {
        Person person = work.forPeople().findById(ana.getPersonId()).orElseThrow();
        List<String> errors = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            MyDataPanel panel = new MyDataPanel();
            MyDataController controller = new MyDataController(root, panel, ana.getPersonId());
            controller.refresh();
            assertTrue(panel.correctButton().isEnabled());

            assertTrue(controller.correct(new Correction(person.getVersion(), "87654321X", "Anna", "Lopez",
                    "anna@example.com", "Street 1", ""), (property, text) -> errors.add(property), errors::add));
            controller.refresh();

            assertTrue(texts(panel.sectionCards().get(0)).contains("anna@example.com"));
            assertEquals(Messages.format("personaldata.correct.nifPending", "16/11/2026 10:00", "87654321X"),
                    panel.pendingNifChangeText());
        });
        assertEquals(List.of(), errors);
    }

    @Test
    void tellsUnderEachFieldWhyTheCorrectionWasRefused() throws Exception {
        Person person = work.forPeople().findById(ana.getPersonId()).orElseThrow();
        Map<String, String> errors = new LinkedHashMap<>();
        SwingUtilities.invokeAndWait(() -> {
            MyDataController controller = new MyDataController(root, new MyDataPanel(), ana.getPersonId());

            assertFalse(controller.correct(new Correction(person.getVersion(), person.getNif(), "", "Lopez", "ana",
                    "Street 1", ""), errors::put, text -> errors.put("", text)));
        });
        assertEquals(Map.of("name", Messages.text("validation.personaldata.name.required"),
                "email", Messages.text("validation.personaldata.email.invalid")), errors);
    }

    @Test
    void savesTheDataInTheFileChosenAndShowsTheDownload(@TempDir Path folder) throws Exception {
        Path target = folder.resolve("my-data.zip");
        SwingUtilities.invokeAndWait(() -> {
            MyDataPanel panel = new MyDataPanel();
            MyDataController controller = new MyDataController(root, panel, ana.getPersonId());
            controller.refresh();
            assertTrue(panel.downloadButton().isEnabled());

            assertTrue(controller.download(target));

            assertTrue(texts(panel.sectionCards().get(8)).contains(Messages.text("personaldata.right.EXPORT")));
        });
        assertTrue(Files.size(target) > 0);
    }

    @Test
    void objectsToBeingFoundFromTheBoxAndRecordsIt() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            MyDataPanel panel = new MyDataPanel();
            MyDataController controller = new MyDataController(root, panel, ana.getPersonId());
            controller.refresh();
            assertTrue(panel.findableBox().isSelected(), "everyone can be found until they object");

            controller.setFindable(false);

            assertFalse(panel.findableBox().isSelected());
            assertTrue(texts(panel.sectionCards().get(8)).contains(Messages.text("personaldata.right.OBJECT")));
        });
        assertFalse(work.forPeople().isFindable(ana.getPersonId()));
    }

    private MyDataPanel refreshed(long personId) {
        MyDataPanel panel = new MyDataPanel();
        new MyDataController(root, panel, personId).refresh();
        return panel;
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
