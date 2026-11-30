package ips103.app.presentation.swing;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Guards that the tests of the presentation need no screen.
 *
 * <p>
 * Antes de esta regla, un test que necesitaba un entorno grafico se omitia solo
 * cuando no lo habia: la suite terminaba en verde sin haber probado nada de lo
 * que decia probar. Ahora las pruebas de presentacion son unitarias y esta
 * comprobacion impide que vuelva a colarse una que abra una ventana, espere a que
 * aparezca o pida un entorno grafico.
 */
class PresentationTestsNeedNoDisplayTest {

    /** Lo que delata a un test que necesita pantalla. */
    private static final List<Pattern> FORBIDDEN = List.of(
            Pattern.compile("\\bisHeadless\\b"),
            Pattern.compile("\\bsetVisible\\s*\\(\\s*true\\s*\\)"),
            Pattern.compile("\\bnew\\s+Robot\\b"),
            Pattern.compile("\\bnew\\s+J(Frame|Dialog)\\b"),
            Pattern.compile("\\bThread\\.sleep\\b"));

    @Test
    void noTestOpensAWindowOrWaitsForOne() throws IOException {
        Path root = Path.of("src", "test", "java", "ips103", "app", "presentation");

        List<String> violations = new ArrayList<>();
        try (Stream<Path> files = Files.walk(root)) {
            files.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(".java"))
                    .filter(path -> !path.getFileName().toString().equals("PresentationTestsNeedNoDisplayTest.java"))
                    .forEach(path -> collect(path, violations));
        }

        assertTrue(violations.isEmpty(),
                () -> "una prueba de presentacion no puede necesitar pantalla:\n"
                        + String.join("\n", violations));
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
            if (forbidden.matcher(source).find())
                violations.add(path.getFileName() + ": usa " + forbidden.pattern());
        }
    }
}
