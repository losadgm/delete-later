package ips103.app.presentation.swing.pool;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;
import java.util.regex.Pattern;

import ips103.app.domain.value.PoolParameter;
import ips103.app.domain.value.PoolReadings;

/** Parses completed fields without rounding, independently of Swing focus events. */
public final class PoolFormModel {
    private static final Pattern DECIMAL = Pattern.compile("[+-]?(?:[0-9]+(?:[.,][0-9]*)?|[.,][0-9]+)");

    public record Field(BigDecimal value, String errorKey, boolean concerning) {
        public boolean valid() { return errorKey == null; }
    }

    public Field check(PoolParameter parameter, String text) {
        String trimmed = text == null ? "" : text.strip();
        if (trimmed.isEmpty())
            return new Field(null, "pool.input.required", false);
        if (!DECIMAL.matcher(trimmed).matches())
            return new Field(null, "pool.input.number", false);
        BigDecimal value;
        try {
            value = new BigDecimal(trimmed.replace(',', '.'));
        } catch (NumberFormatException error) {
            return new Field(null, "pool.input.number", false);
        }
        if (!parameter.isValidInput(value))
            return new Field(null, parameter == PoolParameter.PH ? "pool.input.ph" : "pool.input.concentration", false);
        return new Field(value, null, parameter.isConcerning(value));
    }

    public Map<PoolParameter, Field> checkAll(Map<PoolParameter, String> texts) {
        var fields = new EnumMap<PoolParameter, Field>(PoolParameter.class);
        for (PoolParameter parameter : PoolParameter.values())
            fields.put(parameter, check(parameter, texts.get(parameter)));
        return fields;
    }

    /** Call only after every field is valid. */
    public PoolReadings readings(Map<PoolParameter, Field> fields) {
        if (fields.values().stream().anyMatch(field -> !field.valid()) || fields.size() != PoolParameter.values().length)
            throw new IllegalArgumentException("Correct every field before submitting");
        return new PoolReadings(fields.get(PoolParameter.PH).value(), fields.get(PoolParameter.FREE_CHLORINE).value(),
                fields.get(PoolParameter.ALKALINITY).value(), fields.get(PoolParameter.CYANURIC_ACID).value(),
                fields.get(PoolParameter.CALCIUM_HARDNESS).value());
    }
}
