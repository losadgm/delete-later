package ips103.app.presentation.swing.personaldata;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import ips103.app.presentation.utils.i18n.Messages;

/**
 * Unit tests of what the privacy notice tells.
 */
class PrivacyNoticeTest {
    private static final PrivacyContact CONTACT = new PrivacyContact("Club", "privacy@club.test");
    private final Locale previous = Messages.locale();

    @AfterEach
    void restoreTheLanguage() {
        Messages.setLocale(previous);
    }

    @Test
    void readsTheControllerAndTheContactFromTheConfiguration() {
        assertEquals(new PrivacyContact("IPS103 Sports Club", "privacy@ips103.local"), PrivacyContact.configured());
    }

    @Test
    void theSummaryNamesTheControllerAndTheContactInEveryLanguage() {
        for (Locale locale : List.of(Locale.ENGLISH, Locale.forLanguageTag("es"))) {
            Messages.setLocale(locale);
            for (PrivacyNotice.Audience audience : PrivacyNotice.Audience.values()) {
                String summary = PrivacyNotice.summaryOf(audience, CONTACT);
                assertTrue(summary.contains("Club") && summary.contains("privacy@club.test"), summary);
            }
        }
    }

    @Test
    void theWholeNoticeTellsWhoWhatForOnWhatBasisAndWhereToComplain() {
        Messages.setLocale(Locale.ENGLISH);
        List<PrivacyNotice.Part> parts = PrivacyNotice.partsOf(CONTACT);

        assertEquals(List.of("Data controller", "Purposes", "Legal basis", "Providing your data", "Recipients",
                "Retention", "Your rights", "Minors", "Complaints"),
                parts.stream().map(PrivacyNotice.Part::title).toList());
        assertEquals("Club. Contact: privacy@club.test.", parts.get(0).text());
        assertTrue(parts.get(1).text().contains("automated"), parts.get(1).text());
        assertTrue(parts.get(2).text().contains("6.1.f"), parts.get(2).text());
        assertTrue(parts.get(4).text().contains("bank"), parts.get(4).text());
        assertTrue(parts.get(6).text().contains("privacy@club.test") && parts.get(6).text().contains("restricted"),
                parts.get(6).text());
        assertTrue(parts.get(7).text().contains("privacy@club.test"), parts.get(7).text());
        assertTrue(parts.get(8).text().contains("www.aepd.es"), parts.get(8).text());
    }

    @Test
    void theNoticeIsBuiltWithoutADisplay() {
        PrivacyNotice notice = new PrivacyNotice(PrivacyNotice.Audience.PERSON, CONTACT);
        notice.retranslate();
        assertEquals(2, notice.getComponentCount(), "the summary and the button to read more");
    }
}
