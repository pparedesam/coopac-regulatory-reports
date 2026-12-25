package dev.pparedes.coopacreports.domain;

import java.util.EnumMap;
import java.util.Map;

/** Configurable rule table that maps (credit type, days past due) to a risk category. */
public final class ClassificationPolicy {

    private final Map<CreditType, ClassificationThresholds> rules;

    public ClassificationPolicy(Map<CreditType, ClassificationThresholds> rules) {
        for (CreditType type : CreditType.values()) {
            if (rules == null || rules.get(type) == null) {
                throw new IllegalArgumentException("Missing classification rule for credit type " + type);
            }
        }
        this.rules = new EnumMap<>(rules);
    }

    public RiskCategory classify(CreditType type, int daysPastDue) {
        if (daysPastDue < 0) {
            throw new IllegalArgumentException("Days past due cannot be negative: " + daysPastDue);
        }
        return rules.get(type).classify(daysPastDue);
    }
}
