package lhm.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Helper for monetary values. All money in the system is a {@link BigDecimal}
 * with two decimal places, rounded HALF_UP, to avoid binary floating-point
 * errors that a {@code double} would introduce in billing calculations.
 */
public final class Money {

    public static final BigDecimal ZERO = new BigDecimal("0.00");

    private Money() {
        // static utility class
    }

    public static BigDecimal of(String value) {
        return round(new BigDecimal(value));
    }

    public static BigDecimal round(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    public static boolean isNegative(BigDecimal value) {
        return value.signum() < 0;
    }
}
