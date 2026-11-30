package ips103.app.presentation.swing.course;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.function.BiConsumer;

import javax.swing.JButton;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.testing.CourseEnrollmentDemoFixture;

/** The actual scenario renders all acceptance states through SQL and guarded services. */
class CourseEnrollmentDemoPresentationTest {
    @TempDir Path temporary;

    @ParameterizedTest @ValueSource(strings = {"en", "es"})
    void demoRowsExposeTheFourStatesInBothLanguages(String language) throws Exception {
        var demo = CourseEnrollmentDemoFixture.create(temporary.resolve("demo.db"));
        var root = demo.root("member1");
        SwingUtilities.invokeAndWait(() -> {
            var previous = Messages.locale();
            try {
                Messages.setLocale(Locale.forLanguageTag(language));
                var panel = new MemberCoursesPanel();
                new MemberCoursesController(root.courseEnrollments, root.session, panel, new ImmediateTasks());
                assertTrue(panel.model().loaded);
                assertEquals(List.of("Aqua Zumba", "Badminton", "Circuit training", "Mobility"),
                        panel.cards.stream().limit(4).map(card -> card.course.name()).toList());
                boolean english = language.equals("en");
                assertEquals(english ? "In waiting list (position 2)" : "En lista de espera (posición 2)", panel.cards.get(0).status.getText());
                assertTrue(panel.cards.get(0).actions.isEmpty());
                assertEquals(english ? "5 spots left" : "5 plazas libres", panel.cards.get(1).status.getText());
                assertTrue(panel.cards.get(1).actions.get(0).isEnabled());
                assertEquals(english ? "Course full" : "Curso completo", panel.cards.get(2).status.getText());
                assertEquals(2, panel.cards.get(2).actions.size());
                assertFalse(panel.cards.get(2).actions.get(0).isEnabled());
                assertTrue(panel.cards.get(2).actions.get(1).isEnabled());
                assertEquals(english ? "Enrolled" : "Inscrito", panel.cards.get(3).status.getText());
                assertEquals(List.of(english ? "Quit" : "Darse de baja"),
                        panel.cards.get(3).actions.stream().map(JButton::getText).toList());
            } finally { Messages.setLocale(previous); }
        });
    }

    private static final class ImmediateTasks implements MemberCoursesController.Tasks {
        @Override public <T> void run(Callable<T> operation, BiConsumer<T, Exception> completed) {
            T result;
            try { result = operation.call(); }
            catch (Exception error) { completed.accept(null, error); return; }
            completed.accept(result, null);
        }
    }
}
