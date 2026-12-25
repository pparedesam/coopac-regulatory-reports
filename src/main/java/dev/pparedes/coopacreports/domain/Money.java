package dev.pparedes.coopacreports.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Money is BigDecimal with scale 2 and HALF_EVEN rounding; ratios use scale 4. */
public final class Money {

    public static final RoundingMode ROUNDING = RoundingMode.HALF_EVEN;
    public static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, ROUNDING);

    private Money() {
    }

    public static BigDecimal of(BigDecimal value) {
        return value == null ? ZERO : value.setScale(2, ROUNDING);
    }

    public static BigDecimal of(String value) {
        return of(new BigDecimal(value));
    }

    /** Returns {@code numerator / denominator} at scale 4, or {@code null} when the denominator is zero. */
    public static BigDecimal ratio(BigDecimal numerator, BigDecimal denominator) {
        if (denominator.signum() == 0) {
            return null;
        }
        return numerator.divide(denominator, 4, ROUNDING);
    }
}
