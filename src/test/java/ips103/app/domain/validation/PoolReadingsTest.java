package ips103.app.domain.validation;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import ips103.app.domain.value.PoolParameter;
import ips103.app.domain.value.PoolReadings;

/** Exercises exact boundaries independently of database and presentation. */
class PoolReadingsTest {
    @ParameterizedTest
    @CsvSource({
        "PH,0,true,true", "PH,5.99,true,true", "PH,6.0,true,false",
        "PH,9.0,true,false", "PH,9.01,true,true", "PH,14,true,true",
        "PH,-0.01,false,false", "PH,14.01,false,false",
        "FREE_CHLORINE,0,true,true", "FREE_CHLORINE,0.01,true,false",
        "FREE_CHLORINE,4.99,true,false", "FREE_CHLORINE,5.0,true,true",
        "FREE_CHLORINE,5.01,true,true", "ALKALINITY,39.99,true,true",
        "ALKALINITY,40,true,false", "ALKALINITY,200,true,false",
        "ALKALINITY,200.01,true,true", "CYANURIC_ACID,0,true,false",
        "CYANURIC_ACID,74.99,true,false", "CYANURIC_ACID,75,true,true",
        "CYANURIC_ACID,75.01,true,true", "CALCIUM_HARDNESS,49.99,true,true",
        "CALCIUM_HARDNESS,50,true,false", "CALCIUM_HARDNESS,899,true,false",
        "CALCIUM_HARDNESS,899.01,true,true",
        "FREE_CHLORINE,4.9999999999999999999999999,true,false",
        "CYANURIC_ACID,74.9999999999999999999999999,true,false",
        "PH,9.0000000000000000000000001,true,true"
    })
    void classifiesBoundaries(PoolParameter parameter, String text, boolean valid, boolean concerning) {
        BigDecimal value = new BigDecimal(text);
        assertEquals(valid, parameter.isValidInput(value));
        assertEquals(concerning, parameter.isConcerning(value));
    }

    @ParameterizedTest
    @EnumSource(PoolParameter.class)
    void rejectsMissingNegativeAndOverflowingReadings(PoolParameter parameter) {
        for (BigDecimal invalid : new BigDecimal[] { null, new BigDecimal("-0.01"), new BigDecimal("1E309") }) {
            assertFalse(parameter.isValidInput(invalid));
            assertFalse(parameter.isConcerning(invalid));
        }
        assertTrue(parameter.isValidInput(new BigDecimal("-0.0")));
    }

    @Test
    void collectsEveryMissingFieldAndEveryConcerningParameter() {
        var missing = new PoolReadings(null, null, null, null, null).validate();
        assertEquals(5, missing.errors().size());
        assertTrue(missing.errors().stream().allMatch(error -> error.code().equals("pool.required")));
        var readings = readings("5.99", "0", "39.99", "75", "899.01");
        assertTrue(readings.validate().isValid());
        assertEquals(List.of(PoolParameter.values()), readings.concerningParameters());
    }

    @Test
    void doesNotInventUpperConcentrationLimits() {
        var readings = readings("7", "100000", "100000", "100000", "100000");
        assertTrue(readings.validate().isValid());
        assertEquals(4, readings.concerningParameters().size());
    }

    private PoolReadings readings(String ph, String chlorine, String alkalinity, String acid, String hardness) {
        return new PoolReadings(new BigDecimal(ph), new BigDecimal(chlorine), new BigDecimal(alkalinity),
                new BigDecimal(acid), new BigDecimal(hardness));
    }
}
