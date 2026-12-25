package dev.pparedes.coopacreports.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.Map;

/** Days past due = days between the oldest installment not fully paid at cutoff and the cutoff date. */
public final class DaysPastDue {

    private DaysPastDue() {
    }

    public record Installment(int number, LocalDate dueDate, BigDecimal principalDue) {
    }

    /**
     * @param principalPaidByInstallment principal paid on or before the cutoff, keyed by installment number
     */
    public static int compute(Collection<Installment> installments,
                              Map<Integer, BigDecimal> principalPaidByInstallment,
                              LocalDate cutoff) {
        return installments.stream()
                .filter(i -> !i.dueDate().isAfter(cutoff))
                .filter(i -> principalPaidByInstallment.getOrDefault(i.number(), BigDecimal.ZERO)
                        .compareTo(i.principalDue()) < 0)
                .map(Installment::dueDate)
                .min(LocalDate::compareTo)
                .map(oldest -> (int) ChronoUnit.DAYS.between(oldest, cutoff))
                .orElse(0);
    }
}
