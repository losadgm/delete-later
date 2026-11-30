package ips103.app.presentation.swing.pass;

import ips103.app.presentation.swing.core.ErrorTexts;
import static org.junit.jupiter.api.Assertions.*;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import ips103.app.domain.validation.ValidationResult;
import ips103.app.presentation.utils.i18n.Messages;
import ips103.app.service.exceptions.BusinessException;

class PassLocalizationTest {
    @Test void everyPassLabelAndRuleIsExplicitlyTranslatedInBothCatalogs() throws Exception {
        var english = properties("/i18n/messages.properties");
        var spanish = properties("/i18n/messages_es.properties");
        var keys = new HashSet<String>();
        var pattern = Pattern.compile("Messages\\.(?:text|format)\\(\"(passes\\.[^\"]+)\"");
        try (var files = Files.list(Path.of("src/main/java/ips103/app/presentation/swing/pass"))) {
            for (var path : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                var matches = pattern.matcher(Files.readString(path));
                while (matches.find())
                    if (!matches.group(1).endsWith(".")) keys.add(matches.group(1));
            }
        }
        for (String key : List.of("volume","member","family","perUse","approxPerUse","column.0","column.1","column.2","column.3","column.4","column.5")) keys.add("passes."+key);
        keys.add("hub.feature.passes");
        for (String rule : List.of("member.required","facility.required","facility.notFound","size.invalid","uses.range","member.notFound","member.inactive",
                "cart.required","cart.empty","cart.tooLarge","quantity.negative","payment.required","request.required","request.conflict","quote.changed"))
            keys.add("validation.pass."+rule);
        assertTrue(keys.size()>50);
        for (var catalog : List.of(english,spanish)) {
            for (String key : keys) {
                assertTrue(catalog.containsKey(key),"Missing translation: "+key);
                assertFalse(catalog.getProperty(key).isBlank(),key);
            }
        }
        Set<String> englishKeys = new HashSet<>();
        Set<String> spanishKeys = new HashSet<>();
        english.stringPropertyNames().stream().filter(k -> k.startsWith("passes.")).forEach(englishKeys::add);
        spanish.stringPropertyNames().stream().filter(k -> k.startsWith("passes.")).forEach(spanishKeys::add);
        assertEquals(englishKeys,spanishKeys);
    }
    @Test void rendersStructuredPurchaseErrorsInSpanish() {
        var previous = Messages.locale();
        try {
            Messages.setLocale(Locale.forLanguageTag("es"));
            var error = new BusinessException(ValidationResult.valid().add("memberId","pass.member.inactive"));
            assertEquals("Tu inscripción debe estar activa para comprar bonos.",ErrorTexts.of(error));
            assertEquals("Compra realizada: 4,75 €, 5 usos añadidos.",
                    Messages.format("passes.success", "4,75 €", 5));
        } finally { Messages.setLocale(previous); }
    }
    private static Properties properties(String resource) throws Exception {
        var properties = new Properties();
        try (var input = new InputStreamReader(PassLocalizationTest.class.getResourceAsStream(resource),StandardCharsets.UTF_8)) {
            properties.load(input);
        }
        return properties;
    }
}
