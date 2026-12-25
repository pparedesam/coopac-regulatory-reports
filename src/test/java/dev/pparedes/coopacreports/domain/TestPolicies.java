package dev.pparedes.coopacreports.domain;

import java.math.BigDecimal;
import java.util.Map;

/** The default rule tables from application.yml, for unit tests. */
public final class TestPolicies {

    private TestPolicies() {
    }

    public static ClassificationPolicy classification() {
        ClassificationThresholds retail = new ClassificationThresholds(8, 30, 60, 120);
        return new ClassificationPolicy(Map.of(
                CreditType.SMALL_BUSINESS, retail,
                CreditType.MICROENTERPRISE, retail,
                CreditType.CONSUMER, retail,
                CreditType.MORTGAGE, new ClassificationThresholds(30, 60, 120, 365)));
    }

    public static ProvisionPolicy provisions() {
        return new ProvisionPolicy(
                Map.of(CreditType.SMALL_BUSINESS, new BigDecimal("0.0100"),
                        CreditType.MICROENTERPRISE, new BigDecimal("0.0100"),
                        CreditType.CONSUMER, new BigDecimal("0.0100"),
                        CreditType.MORTGAGE, new BigDecimal("0.0070")),
                Map.of(RiskCategory.CPP, new BigDecimal("0.05"), RiskCategory.DEFICIENTE, new BigDecimal("0.25"),
                        RiskCategory.DUDOSO, new BigDecimal("0.60"), RiskCategory.PERDIDA, new BigDecimal("1.00")),
                Map.of(RiskCategory.CPP, new BigDecimal("0.025"), RiskCategory.DEFICIENTE, new BigDecimal("0.125"),
                        RiskCategory.DUDOSO, new BigDecimal("0.30"), RiskCategory.PERDIDA, new BigDecimal("0.60")));
    }
}
