package ips103.app.presentation.swing.dashboard;

import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Currency;

import ips103.app.presentation.utils.i18n.Messages;

/** Writes the figures of the dashboard in the language in use. */
final class DashboardTexts {
    private static final Currency EURO = Currency.getInstance("EUR");
    private static final int CENTS_PER_EURO = 100;
    private static final DateTimeFormatter DAY_OF_MONTH = DateTimeFormatter.ofPattern("dd/MM");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/uuuu");

    private DashboardTexts() {
    }

    /**
     * An amount, with its cents.
     *
     * @param cents the amount, in euro cents.
     * @return the amount, such as {@code 35,00 €}.
     */
    static String money(long cents) {
        return currency(2).format((double) cents / CENTS_PER_EURO);
    }

    /**
     * An amount of the scale of a chart, in whole euros.
     *
     * @param cents the amount, in euro cents.
     * @return the amount, such as {@code 35 €}.
     */
    static String wholeMoney(double cents) {
        return currency(0).format(cents / CENTS_PER_EURO);
    }

    /**
     * A share as a percentage, without decimals.
     *
     * @param share from 0 to 1.
     * @return the share, such as {@code 42 %}.
     */
    static String percent(double share) {
        return NumberFormat.getPercentInstance(Messages.locale()).format(share);
    }

    /**
     * A number with one decimal at most.
     *
     * @param number the number.
     * @return the number, such as {@code 1.5}.
     */
    static String decimal(double number) {
        NumberFormat format = NumberFormat.getNumberInstance(Messages.locale());
        format.setMaximumFractionDigits(1);
        return format.format(number);
    }

    /**
     * A day without its year, for the labels of a chart.
     *
     * @param day the day.
     * @return the day, such as {@code 02/11}.
     */
    static String dayOfMonth(LocalDate day) {
        return DAY_OF_MONTH.format(day);
    }

    /**
     * A day.
     *
     * @param day the day.
     * @return the day, such as {@code 02/11/2026}.
     */
    static String day(LocalDate day) {
        return DAY.format(day);
    }

    private static NumberFormat currency(int decimals) {
        NumberFormat format = NumberFormat.getCurrencyInstance(Messages.locale());
        format.setCurrency(EURO);
        format.setMinimumFractionDigits(decimals);
        format.setMaximumFractionDigits(decimals);
        return format;
    }
}
