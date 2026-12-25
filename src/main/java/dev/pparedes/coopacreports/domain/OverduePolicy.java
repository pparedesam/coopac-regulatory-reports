package dev.pparedes.coopacreports.domain;

import java.util.EnumMap;
import java.util.Map;

/** Decides when a loan moves into the overdue portfolio used for the NPL ratio. */
public final class OverduePolicy {

    private final Map<CreditType, Integer> overdueAfterDays;

    public OverduePolicy(Map<CreditType, Integer> overdueAfterDays) {
        for (CreditType type : CreditType.values()) {
            Integer days = overdueAfterDays == null ? null : overdueAfterDays.get(type);
            if (days == null || days < 0) {
                throw new IllegalArgumentException("Missing or negative overdue threshold for " + type);
            }
        }
        this.overdueAfterDays = new EnumMap<>(overdueAfterDays);
    }

    public boolean isOverdue(CreditType type, int daysPastDue) {
        return daysPastDue > overdueAfterDays.get(type);
    }
}
