package ips103.app.presentation.swing.dashboard;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import ips103.app.presentation.utils.i18n.Messages;

class DashboardTextsTest {

    @AfterEach
    void resetLanguage() {
        Messages.setLocale(Locale.ENGLISH);
    }

    @Test
    void writesAmountsInEurosInTheLanguageInUse() {
        assertEquals("€35.00", DashboardTexts.money(3500));
        assertEquals("€45", DashboardTexts.wholeMoney(4500));
        Messages.setLocale(Locale.forLanguageTag("es"));
        assertEquals("35,00 €", DashboardTexts.money(3500));
    }

    @Test
    void writesSharesAndAverages() {
        assertEquals("42%", DashboardTexts.percent(0.42));
        assertEquals("1.5", DashboardTexts.decimal(1.5));
        assertEquals("2", DashboardTexts.decimal(2));
    }

    @Test
    void writesTheDays() {
        LocalDate day = LocalDate.of(2026, 11, 2);
        assertEquals("02/11", DashboardTexts.dayOfMonth(day));
        assertEquals("02/11/2026", DashboardTexts.day(day));
    }
}
