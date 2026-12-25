package dev.pparedes.coopacreports.domain;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;

/**
 * Required provisions. NORMAL exposures carry a generic rate by credit type; the other categories
 * carry a specific rate, lower for the portion of the balance covered by preferred collateral.
 */
public final class ProvisionPolicy {

    private final Map<CreditType, BigDecimal> generic;
    private final Map<RiskCategory, BigDecimal> withoutCollateral;
    private final Map<RiskCategory, BigDecimal> withPreferredCollateral;

    public ProvisionPolicy(Map<CreditType, BigDecimal> generic,
                           Map<RiskCategory, BigDecimal> withoutCollateral,
                           Map<RiskCategory, BigDecimal> withPreferredCollateral) {
        for (CreditType type : CreditType.values()) {
            requireRate(generic, type, "generic");
        }
        for (RiskCategory category : RiskCategory.values()) {
            if (category == RiskCategory.NORMAL) continue;
            requireRate(withoutCollateral, category, "without-collateral");
            requireRate(withPreferredCollateral, category, "with-preferred-collateral");
            if (withPreferredCollateral.get(category).compareTo(withoutCollateral.get(category)) > 0) {
                throw new IllegalArgumentException("Collateralized rate for " + category
                        + " cannot exceed the uncollateralized rate");
            }
        }
        this.generic = new EnumMap<>(generic);
        this.withoutCollateral = new EnumMap<>(withoutCollateral);
        this.withPreferredCollateral = new EnumMap<>(withPreferredCollateral);
    }

    /**
     * @param balance                 outstanding principal, scale 2, non-negative
     * @param preferredCollateralValue appraised value of preferred collateral (zero when none)
     */
    public Provision calculate(CreditType type, RiskCategory category, BigDecimal balance,
                               BigDecimal preferredCollateralValue) {
        if (balance.signum() < 0) {
            throw new IllegalArgumentException("Balance cannot be negative: " + balance);
        }
        if (category == RiskCategory.NORMAL) {
            return new Provision(Money.ZERO, Money.of(balance.multiply(generic.get(type))));
        }
        BigDecimal covered = Money.of(balance.min(preferredCollateralValue.max(BigDecimal.ZERO)));
        BigDecimal uncovered = balance.subtract(covered);
        BigDecimal amount = covered.multiply(withPreferredCollateral.get(category))
                .add(uncovered.multiply(withoutCollateral.get(category)));
        return new Provision(covered, Money.of(amount));
    }

    private static <K> void requireRate(Map<K, BigDecimal> rates, K key, String table) {
        BigDecimal rate = rates == null ? null : rates.get(key);
        if (rate == null || rate.signum() < 0 || rate.compareTo(BigDecimal.ONE) > 0) {
            throw new IllegalArgumentException("Provision rate %s[%s] must be between 0 and 1, was %s"
                    .formatted(table, key, rate));
        }
    }

    /** Provision result: balance portion covered by preferred collateral and the provision amount. */
    public record Provision(BigDecimal coveredAmount, BigDecimal amount) {
    }
}
