package ips103.app.domain.value;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import ips103.app.domain.validation.ValidationResult;

/** One complete set of readings; concentrations are in ppm, pH is unitless. */
public record PoolReadings(BigDecimal ph, BigDecimal freeChlorine, BigDecimal alkalinity,
        BigDecimal cyanuricAcid, BigDecimal calciumHardness) {

    /** Returns the value of a parameter without formatting or rounding it. */
    public BigDecimal valueOf(PoolParameter parameter) {
        return switch (parameter) {
            case PH -> ph;
            case FREE_CHLORINE -> freeChlorine;
            case ALKALINITY -> alkalinity;
            case CYANURIC_ACID -> cyanuricAcid;
            case CALCIUM_HARDNESS -> calciumHardness;
        };
    }

    /** Invalid inputs block saving; concerning values do not. */
    public ValidationResult validate() {
        ValidationResult result = ValidationResult.valid();
        for (PoolParameter parameter : PoolParameter.values()) {
            BigDecimal value = valueOf(parameter);
            if (!parameter.isValidInput(value))
                result.add(parameter.property(), value == null ? "pool.required" : "pool.invalidReading");
        }
        return result;
    }

    /** The parameters to include in a water-quality report. */
    public List<PoolParameter> concerningParameters() {
        return Arrays.stream(PoolParameter.values())
                .filter(parameter -> parameter.isConcerning(valueOf(parameter))).toList();
    }
}
