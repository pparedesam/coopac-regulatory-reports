package dev.pparedes.coopacreports.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ClassificationPolicyTest {

    private final ClassificationPolicy policy = TestPolicies.classification();

    @ParameterizedTest(name = "{0} at {1} days -> {2}")
    @CsvSource(textBlock = """
            CONSUMER,         0,   NORMAL
            CONSUMER,         8,   NORMAL
            CONSUMER,         9,   CPP
            CONSUMER,         30,  CPP
            CONSUMER,         31,  DEFICIENTE
            CONSUMER,         60,  DEFICIENTE
            CONSUMER,         61,  DUDOSO
            CONSUMER,         120, DUDOSO
            CONSUMER,         121, PERDIDA
            MICROENTERPRISE,  8,   NORMAL
            MICROENTERPRISE,  9,   CPP
            MICROENTERPRISE,  45,  DEFICIENTE
            MICROENTERPRISE,  121, PERDIDA
            SMALL_BUSINESS,   30,  CPP
            SMALL_BUSINESS,   112, DUDOSO
            SMALL_BUSINESS,   500, PERDIDA
            MORTGAGE,         0,   NORMAL
            MORTGAGE,         30,  NORMAL
            MORTGAGE,         31,  CPP
            MORTGAGE,         60,  CPP
            MORTGAGE,         61,  DEFICIENTE
            MORTGAGE,         120, DEFICIENTE
            MORTGAGE,         121, DUDOSO
            MORTGAGE,         365, DUDOSO
            MORTGAGE,         366, PERDIDA
            """)
    void classifiesByCreditTypeAndDaysPastDue(CreditType type, int daysPastDue, RiskCategory expected) {
        assertThat(policy.classify(type, daysPastDue)).isEqualTo(expected);
    }

    @Test
    void rejectsNegativeDaysPastDue() {
        assertThatThrownBy(() -> policy.classify(CreditType.CONSUMER, -1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void ruleTableMustCoverEveryCreditType() {
        assertThatThrownBy(() -> new ClassificationPolicy(
                Map.of(CreditType.CONSUMER, new ClassificationThresholds(8, 30, 60, 120))))
                .hasMessageContaining("Missing classification rule");
    }

    @Test
    void thresholdsMustBeStrictlyIncreasing() {
        assertThatThrownBy(() -> new ClassificationThresholds(8, 30, 30, 120))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
