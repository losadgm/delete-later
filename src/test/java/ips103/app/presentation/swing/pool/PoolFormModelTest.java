package ips103.app.presentation.swing.pool;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.EnumMap;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import ips103.app.domain.value.PoolParameter;

class PoolFormModelTest {
    private final PoolFormModel model = new PoolFormModel();

    @ParameterizedTest
    @ValueSource(strings = { "7.2", "7,2", "  +7.2  ", "007.20" })
    void acceptsExactOrdinaryDecimalsWithEitherSeparator(String text) {
        var check = model.check(PoolParameter.PH, text);
        assertTrue(check.valid());
        assertEquals(0, new BigDecimal("7.2").compareTo(check.value()));
        assertFalse(check.concerning());
    }

    @ParameterizedTest
    @ValueSource(strings = { "abc", "NaN", "Infinity", "-Infinity", "1e2", "7 ppm", "1,000.2", "1.000,2",
            "7 2", "--7", "+", "-", ".", "," })
    void rejectsMalformedOrIncompleteCompletedValues(String text) {
        assertEquals("pool.input.number", model.check(PoolParameter.FREE_CHLORINE, text).errorKey());
    }

    @ParameterizedTest
    @CsvSource({
        "PH,-0.1,pool.input.ph", "PH,14.01,pool.input.ph",
        "FREE_CHLORINE,-0.1,pool.input.concentration",
        "ALKALINITY,-1,pool.input.concentration",
        "CYANURIC_ACID,-1,pool.input.concentration",
        "CALCIUM_HARDNESS,-1,pool.input.concentration"
    })
    void reportsDomainErrorsForTheCorrectField(PoolParameter parameter, String text, String errorKey) {
        assertEquals(errorKey, model.check(parameter, text).errorKey());
    }

    @Test
    void rejectsOverflowButPreservesPrecisionAtAThreshold() {
        assertEquals("pool.input.concentration", model.check(PoolParameter.FREE_CHLORINE, "9".repeat(400)).errorKey());
        assertFalse(model.check(PoolParameter.FREE_CHLORINE, "4.99999999999999999999999").concerning());
        assertTrue(model.check(PoolParameter.FREE_CHLORINE, "5").concerning());
        assertTrue(model.check(PoolParameter.FREE_CHLORINE, "-0.0").concerning());
        assertTrue(model.check(PoolParameter.PH, "9.00000000000000000000001").concerning());
    }

    @Test
    void requiresEveryParameterBeforeBuildingACompleteSubmission() {
        var texts = new EnumMap<PoolParameter, String>(PoolParameter.class);
        assertEquals(5, model.checkAll(texts).values().stream().filter(field -> !field.valid()).count());
        assertEquals("pool.input.required", model.check(PoolParameter.PH, "  ").errorKey());
        assertThrows(IllegalArgumentException.class, () -> model.readings(model.checkAll(texts)));
        texts.put(PoolParameter.PH, "7,2");
        texts.put(PoolParameter.FREE_CHLORINE, "1");
        texts.put(PoolParameter.ALKALINITY, "100");
        texts.put(PoolParameter.CYANURIC_ACID, "40");
        texts.put(PoolParameter.CALCIUM_HARDNESS, "200");
        assertTrue(model.readings(model.checkAll(texts)).validate().isValid());
    }
}
