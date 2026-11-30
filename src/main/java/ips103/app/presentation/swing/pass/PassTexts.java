package ips103.app.presentation.swing.pass;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Currency;
import ips103.app.presentation.utils.i18n.Messages;

/** Locale-aware formatting of integer EUR cents. */
final class PassTexts {
    private PassTexts() { }
    static String money(int cents) {
        var format = NumberFormat.getCurrencyInstance(Messages.locale());
        format.setCurrency(Currency.getInstance("EUR"));
        return format.format(BigDecimal.valueOf(cents, 2));
    }
}
