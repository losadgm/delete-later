package ips103.app.domain.value;

import java.math.BigDecimal;

/** Input domains and acceptable ranges for manually measured pool water. */
public enum PoolParameter {
    PH("ph", "6.0", "9.0", true, true),
    FREE_CHLORINE("freeChlorine", "0", "5.0", false, false),
    ALKALINITY("alkalinity", "40", "200", true, true),
    CYANURIC_ACID("cyanuricAcid", "0", "75", true, false),
    CALCIUM_HARDNESS("calciumHardness", "50", "899", true, true);

    private final String property;
    private final BigDecimal minimum;
    private final BigDecimal maximum;
    private final boolean minimumIncluded;
    private final boolean maximumIncluded;

    PoolParameter(String property, String minimum, String maximum,
            boolean minimumIncluded, boolean maximumIncluded) {
        this.property = property;
        this.minimum = new BigDecimal(minimum);
        this.maximum = new BigDecimal(maximum);
        this.minimumIncluded = minimumIncluded;
        this.maximumIncluded = maximumIncluded;
    }

    /** Stable field name used by validation and presentation. */
    public String property() {
        return property;
    }

    /** Acceptable bounds, retained as exact decimals for automatic reports. */
    public BigDecimal acceptableMinimum() { return minimum; }
    public BigDecimal acceptableMaximum() { return maximum; }
    public boolean includesMinimum() { return minimumIncluded; }
    public boolean includesMaximum() { return maximumIncluded; }

    /** Missing, negative, overflowing or out-of-domain values are input errors. */
    public boolean isValidInput(BigDecimal value) {
        return value != null && Double.isFinite(value.doubleValue()) && value.signum() >= 0
                && (this != PH || value.compareTo(BigDecimal.valueOf(14)) <= 0);
    }

    /** Only realistic readings outside the acceptable range require reporting. */
    public boolean isConcerning(BigDecimal value) {
        if (!isValidInput(value))
            return false;
        int low = value.compareTo(minimum);
        int high = value.compareTo(maximum);
        return low < 0 || (low == 0 && !minimumIncluded)
                || high > 0 || (high == 0 && !maximumIncluded);
    }
}
