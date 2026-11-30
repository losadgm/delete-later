package ips103.app.presentation.swing.pool;

import ips103.app.domain.value.PoolParameter;
import ips103.app.presentation.utils.i18n.Messages;

/** Translated labels and the story's acceptable ranges. */
public final class PoolTexts {
    private PoolTexts() { }

    public static String parameter(PoolParameter parameter) {
        return Messages.text("pool.parameter." + parameter.property());
    }

    public static String range(PoolParameter parameter) {
        return Messages.text("pool.range." + parameter.property());
    }

    public static String warning(PoolParameter parameter) {
        return Messages.format("pool.warning", range(parameter));
    }
}
