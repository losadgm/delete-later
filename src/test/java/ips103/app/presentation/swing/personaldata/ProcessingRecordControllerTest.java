package ips103.app.presentation.swing.personaldata;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ips103.app.CompositionRoot;
import ips103.app.domain.entity.Employee;
import ips103.app.domain.entity.Member;
import ips103.app.domain.entity.User;
import ips103.app.domain.entity.User.Role;
import ips103.app.domain.value.MemberCategory;
import ips103.app.domain.value.ProcessingActivity;
import ips103.app.domain.value.SecurityMeasure;
import ips103.app.persistence.memory.InMemoryCommandExecutor;
import ips103.app.persistence.memory.InMemoryUnitOfWork;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.exceptions.BusinessException;

/** The record of processing activities over the in-memory adapter, without opening a window. */
class ProcessingRecordControllerTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 16);
    private static final PrivacyContact CONTACT = new PrivacyContact("Club", "privacy@club.test");

    private InMemoryUnitOfWork work;
    private CompositionRoot root;
    private User anaAccount;
    private User admin;

    @BeforeEach
    void setUp() throws BusinessException {
        work = new InMemoryUnitOfWork();
        root = new CompositionRoot(new InMemoryCommandExecutor(work));
        root.clock.set(TODAY.atTime(10, 0), ZoneId.systemDefault());
        Member ana = work.forMembers().save(new Member(0, 0, 0, 0, "12345678Z", "Ana", "Lopez", "ana@example.com",
                "Street 1", "", true, MemberCategory.STANDARD, false));
        anaAccount = work.forUsers().save(new User(0, 0, ana.getPersonId(), "ana", Role.MEMBER));
        root.session.login(root.users.principalOf(anaAccount));
        root.personalData.requestErasure(ana.getPersonId(), "ana");
        Employee boss = new Employee();
        boss.setNif("33333333P");
        boss.setName("Boss");
        boss.setSurname("Lopez");
        boss.setEmail("boss@example.com");
        boss.setAddressLine1("Street 1");
        boss.setActive(true);
        boss = work.forEmployees().save(boss);
        admin = work.forUsers().save(new User(0, 0, boss.getPersonId(), "boss", Role.ADMIN));
        root.session.login(root.users.principalOf(admin));
    }

    @Test
    void showsEveryActivityWithItsGroundsAndEveryRequest() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            ProcessingRecordPanel panel = refreshed();

            String activities = texts(panel.sectionCards().get(0));
            for (ProcessingActivity activity : ProcessingActivity.values())
                assertTrue(activities.contains(Messages.text("processing.activity." + activity.name())), activity.name());
            assertTrue(activities.contains(Messages.text("processing.basis.LEGAL_OBLIGATION")), activities);
            assertTrue(activities.contains("privacy@club.test"), "the record names the controller");
            assertTrue(activities.contains(Messages.text("processing.recipients.PASSES_AND_RECEIPTS")),
                    "the record names the bank that receives the payers");
            assertTrue(activities.contains(Messages.text("processing.retention.REQUESTS")), activities);

            String security = texts(panel.sectionCards().get(1));
            for (SecurityMeasure measure : SecurityMeasure.values())
                assertTrue(security.contains(Messages.text("processing.measure." + measure.name())), measure.name());

            String history = texts(panel.sectionCards().get(2));
            assertTrue(history.contains(Messages.format("personaldata.requests.item", "Ana", "Lopez", "12345678Z")),
                    history);
            assertTrue(history.contains(Messages.text("personaldata.right.ERASE")), history);
            assertTrue(history.contains(Messages.text("personaldata.request.status.PENDING")), history);
            assertEquals("", panel.errorText());
        });
    }

    @Test
    void tellsAMemberTheyMayNotConsultIt() throws Exception {
        root.session.login(root.users.principalOf(anaAccount));

        SwingUtilities.invokeAndWait(() -> {
            ProcessingRecordPanel panel = refreshed();

            assertFalse(panel.errorText().isEmpty(), "the session is told it may not");
            assertTrue(texts(panel.sectionCards().get(2)).contains(Messages.text("processing.history.empty")));
        });
    }

    private ProcessingRecordPanel refreshed() {
        ProcessingRecordPanel panel = new ProcessingRecordPanel(CONTACT);
        new ProcessingRecordController(root, panel).refresh();
        return panel;
    }

    /** Every text of a component and of what it holds, tooltips included. */
    private static String texts(Component component) {
        List<String> texts = new ArrayList<>();
        collect(component, texts);
        return String.join("\n", texts);
    }

    private static void collect(Component component, List<String> texts) {
        if (component instanceof JLabel label) {
            texts.add(label.getText());
            if (label.getToolTipText() != null)
                texts.add(label.getToolTipText());
        }
        if (component instanceof JTextComponent text)
            texts.add(text.getText());
        if (component instanceof Container container)
            for (Component child : container.getComponents())
                collect(child, texts);
    }
}
