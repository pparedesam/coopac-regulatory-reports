package dev.pparedes.coopacreports.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProvisionPolicyTest {

    private final ProvisionPolicy policy = TestPolicies.provisions();

    @ParameterizedTest(name = "{0} {1} balance {2} collateral {3} -> covered {4}, provision {5}")
    @CsvSource(textBlock = """
            CONSUMER,       NORMAL,     1000.00,   0,         0.00,     10.00
            MORTGAGE,       NORMAL,     118000.00, 200000.00, 0.00,     826.00
            CONSUMER,       CPP,        1000.00,   0,         0.00,     50.00
            CONSUMER,       DEFICIENTE, 900.00,    0,         0.00,     225.00
            SMALL_BUSINESS, DUDOSO,     40000.00,  30000.00,  30000.00, 15000.00
            SMALL_BUSINESS, DUDOSO,     40000.00,  90000.00,  40000.00, 12000.00
            MORTGAGE,       PERDIDA,    50000.00,  20000.00,  20000.00, 42000.00
            MICROENTERPRISE,CPP,        333.33,    0,         0.00,     16.67
            """)
    void computesProvisionWithCollateralSplit(CreditType type, RiskCategory category, BigDecimal balance,
                                             BigDecimal collateral, BigDecimal covered, BigDecimal provision) {
        ProvisionPolicy.Provision result = policy.calculate(type, category, balance, collateral);

        assertThat(result.coveredAmount()).isEqualByComparingTo(covered);
        assertThat(result.amount()).isEqualTo(provision.setScale(2));
    }

    @Test
    void roundsHalfEvenOnlyOnceAtTheEnd() {
        // 0.50 * 1% = 0.005 -> 0.00 (half-even), 1.50 * 1% = 0.015 -> 0.02
        assertThat(policy.calculate(CreditType.CONSUMER, RiskCategory.NORMAL, new BigDecimal("0.50"), BigDecimal.ZERO)
                .amount()).isEqualTo(new BigDecimal("0.00"));
        assertThat(policy.calculate(CreditType.CONSUMER, RiskCategory.NORMAL, new BigDecimal("1.50"), BigDecimal.ZERO)
                .amount()).isEqualTo(new BigDecimal("0.02"));
        // covered 100.01 * 2.5% = 2.50025 plus uncovered 0.99 * 5% = 0.0495 -> 2.54975 -> 2.55
        assertThat(policy.calculate(CreditType.CONSUMER, RiskCategory.CPP, new BigDecimal("101.00"),
                new BigDecimal("100.01")).amount()).isEqualTo(new BigDecimal("2.55"));
    }

    @Test
    void rejectsNegativeBalance() {
        assertThatThrownBy(() -> policy.calculate(CreditType.CONSUMER, RiskCategory.CPP, new BigDecimal("-1.00"),
                BigDecimal.ZERO)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsRatesOutsideZeroToOne() {
        Map<RiskCategory, BigDecimal> broken = new HashMap<>(Map.of(RiskCategory.CPP, new BigDecimal("0.05"),
                RiskCategory.DEFICIENTE, new BigDecimal("0.25"), RiskCategory.DUDOSO, new BigDecimal("0.60"),
                RiskCategory.PERDIDA, new BigDecimal("1.50")));
        assertThatThrownBy(() -> new ProvisionPolicy(genericRates(), broken, broken))
                .hasMessageContaining("without-collateral[PERDIDA]");
    }

    private static Map<CreditType, BigDecimal> genericRates() {
        Map<CreditType, BigDecimal> generic = new HashMap<>();
        for (CreditType t : CreditType.values()) {
            generic.put(t, new BigDecimal("0.01"));
        }
        return generic;
    }

    @Test
    void collateralizedRateCannotExceedUncollateralizedRate() {
        Map<RiskCategory, BigDecimal> without = Map.of(RiskCategory.CPP, new BigDecimal("0.05"),
                RiskCategory.DEFICIENTE, new BigDecimal("0.25"), RiskCategory.DUDOSO, new BigDecimal("0.60"),
                RiskCategory.PERDIDA, BigDecimal.ONE);
        Map<RiskCategory, BigDecimal> with = new HashMap<>(without);
        with.put(RiskCategory.CPP, new BigDecimal("0.10"));
        assertThatThrownBy(() -> new ProvisionPolicy(genericRates(), without, with))
                .hasMessageContaining("cannot exceed");
    }
}
