package ips103.app.presentation.swing;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Guards the split between view and controller: una vista pinta y avisa, el
 * controlador habla con los casos de uso.
 *
 * <p>
 * Sin esta comprobacion la regla es solo una costumbre: cualquier vista puede
 * importar un servicio y llamarlo, y nadie lo nota hasta que hay que cambiar el
 * caso de uso. Paso exactamente eso con la ventana de solicitudes, que consultaba
 * el saldo por su cuenta.
 *
 * <p>
 * Lo que se prohibe a una vista son los casos de uso (los tipos
 * {@code ...Service}) y los errores de negocio ({@code ...service.exceptions}):
 * son los dos lazos por los que una vista acaba decidiendo. Los datos que el
 * servicio devuelve —un resumen de usuario, por ejemplo— no se prohiben aqui.
 *
 * @see PresentationTestsNeedNoDisplayTest
 */
class PresentationLayersTest {

    /**
     * Views taken from main as they were, before the split between view and
     * controller existed. They are the price of the downgrade: the branch keeps the
     * screens of main and only the new windows are born split. The list must not
     * grow: a new window goes through a controller.
     */
    private static final List<String> LEGACY_VIEWS = List.of(
            "TimeOffRequestView.java", "CreateWorkTeamView.java", "EmployeeFormView.java", "EmployeeListView.java",
            "TicketsView.java", "TicketDetailView.java", "NewTicketView.java", "WeekTimetablePanel.java",
            "TimeOffReviewPanel.java");

    /** Las clases que son una ventana: pintan y avisan, no deciden. */
    private static final Pattern VIEW_FILE = Pattern.compile(".*(View|Dialog|Panel)\\.java$");

    /** Lo que una vista no puede importar. */
    private static final List<Pattern> FORBIDDEN = List.of(
            Pattern.compile("^import ips103\\.app\\.service\\.[\\w.]*Service;", Pattern.MULTILINE),
            Pattern.compile("^import ips103\\.app\\.service\\.exceptions\\.", Pattern.MULTILINE));

    @Test
    void aViewNeverCallsAUseCase() throws IOException {
        Path root = Path.of("src", "main", "java", "ips103", "app", "presentation", "swing");

        List<String> violations = new ArrayList<>();
        try (Stream<Path> files = Files.walk(root)) {
            files.filter(Files::isRegularFile)
                    .filter(path -> VIEW_FILE.matcher(path.getFileName().toString()).matches())
                    .filter(PresentationLayersTest::isNotAController)
                    .filter(path -> !LEGACY_VIEWS.contains(path.getFileName().toString()))
                    .forEach(path -> collect(path, violations));
        }

        assertTrue(violations.isEmpty(),
                () -> "una vista no puede hablar con un caso de uso:\n" + String.join("\n", violations));
    }

    /**
     * Un controlador se llama como la vista, y esa es la unica clase de la pareja
     * que puede tocar el servicio.
     */
    private static boolean isNotAController(Path path) {
        return !path.getFileName().toString().contains("Controller");
    }

    private static void collect(Path path, List<String> violations) {
        String source;
        try {
            source = Files.readString(path, StandardCharsets.UTF_8);
        } catch (IOException error) {
            violations.add(path + ": no se pudo leer (" + error.getMessage() + ")");
            return;
        }
        for (Pattern forbidden : FORBIDDEN) {
            Matcher matcher = forbidden.matcher(source);
            while (matcher.find())
                violations.add(path.getFileName() + ": " + matcher.group().strip());
        }
    }
}
