package dev.pparedes.coopacreports.domain;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * A debtor carries a single classification: the worst one among all of its loans.
 */
public final class DebtorAlignment {

    private DebtorAlignment() {
    }

    public static <T> Map<Long, RiskCategory> worstByDebtor(Collection<T> loans,
                                                           Function<T, Long> debtorId,
                                                           Function<T, RiskCategory> category) {
        Map<Long, RiskCategory> worst = new HashMap<>();
        for (T loan : loans) {
            worst.merge(debtorId.apply(loan), category.apply(loan), RiskCategory::worst);
        }
        return worst;
    }
}
