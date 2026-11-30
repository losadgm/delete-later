package ips103.app.service.auth.guard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.lang.reflect.Modifier;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import ips103.app.service.Command;

/**
 * Checks that every command of the service layer declares who may run it, so
 * none is denied by the guard by mistake.
 */
class CommandPermissionsTest {

    @Test
    void everyCommandDeclaresItsPermissionsOrIsPublic() throws Exception {
        List<Class<?>> commands = commands();

        assertFalse(commands.isEmpty(), "the commands were not found");
        List<String> undeclared = commands.stream()
                .filter(command -> command.isAnnotationPresent(RequiresPermission.class) == command
                        .isAnnotationPresent(Public.class))
                .map(Class::getName).toList();
        assertEquals(List.of(), undeclared,
                "each command needs either @RequiresPermission or @Public, not both nor none");
    }

    @Test
    void everyCommandThatRequiresPermissionsNamesAtLeastOne() throws Exception {
        List<String> empty = commands().stream()
                .filter(command -> command.isAnnotationPresent(RequiresPermission.class))
                .filter(command -> command.getAnnotation(RequiresPermission.class).value().length == 0)
                .map(Class::getName).toList();

        assertEquals(List.of(), empty);
    }

    /** The concrete commands compiled from the service layer. */
    private static List<Class<?>> commands() throws IOException, URISyntaxException {
        Path classes = Path.of(Command.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        Path service = classes.resolve("ips103/app/service");
        try (Stream<Path> files = Files.walk(service)) {
            return files.filter(file -> file.toString().endsWith(".class"))
                    .map(file -> classes.relativize(file).toString()
                            .replace(classes.getFileSystem().getSeparator(), ".").replace(".class", ""))
                    .<Class<?>>map(CommandPermissionsTest::load)
                    .filter(Command.class::isAssignableFrom)
                    .filter(type -> !type.isInterface() && !Modifier.isAbstract(type.getModifiers()))
                    .filter(type -> !type.isAnonymousClass() && !type.isSynthetic())
                    .toList();
        }
    }

    private static Class<?> load(String name) {
        try {
            return Class.forName(name, false, CommandPermissionsTest.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("Cannot load " + name, e);
        }
    }
}
