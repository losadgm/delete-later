package ips103.app.presentation.swing.dashboard;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ips103.app.presentation.swing.dashboard.Trend.Better;
import ips103.app.presentation.swing.dashboard.Trend.Tone;
import ips103.app.presentation.utils.i18n.Messages;

class TrendTest {

    @BeforeEach
    void inEnglish() {
        Messages.setLocale(Locale.ENGLISH);
    }

    @AfterEach
    void backToEnglish() {
        Messages.setLocale(Locale.ENGLISH);
    }

    @Test
    void writesTheChangeAsAShareOfWhatItWas() {
        assertEquals(new Trend("+10%", Tone.SUCCESS), Trend.of(110, 100, Better.MORE, String::valueOf));
        assertEquals(new Trend("-25%", Tone.WARNING), Trend.of(75, 100, Better.MORE, String::valueOf));
    }

    @Test
    void moreOfWhatShouldBeLessIsAWarning() {
        assertEquals(new Trend("+50%", Tone.WARNING), Trend.of(3, 2, Better.LESS, String::valueOf));
        assertEquals(new Trend("-50%", Tone.SUCCESS), Trend.of(1, 2, Better.LESS, String::valueOf));
    }

    @Test
    void writesTheDifferenceWhenThereWasNothingBefore() {
        assertEquals(new Trend("+€9.00", Tone.SUCCESS),
                Trend.of(900, 0, Better.MORE, cents -> DashboardTexts.money((long) cents)));
    }

    @Test
    void aChangeThatRoundsToNothingIsNoChange() {
        Trend none = new Trend("No change", Tone.NEUTRAL);

        assertEquals(none, Trend.of(0, 0, Better.MORE, String::valueOf));
        assertEquals(none, Trend.of(1000, 1001, Better.MORE, String::valueOf));
        assertEquals(none, Trend.ofShare(0.501, 0.5));
    }

    @Test
    void writesTheChangeOfAShareInPoints() {
        assertEquals(new Trend("+3 pp", Tone.SUCCESS), Trend.ofShare(0.53, 0.5));
        assertEquals(new Trend("-10 pp", Tone.WARNING), Trend.ofShare(0.4, 0.5));
    }

    @Test
    void writesTheChangeInTheLanguageInUse() {
        Messages.setLocale(Locale.forLanguageTag("es"));

        assertEquals("+3 p. p.", Trend.ofShare(0.53, 0.5).change());
        assertEquals("Sin cambios", Trend.of(1, 1, Better.MORE, String::valueOf).change());
    }
}
