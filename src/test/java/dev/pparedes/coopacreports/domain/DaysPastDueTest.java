package dev.pparedes.coopacreports.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DaysPastDueTest {

    private static final LocalDate CUTOFF = LocalDate.of(2024, 6, 30);
    private static final BigDecimal HUNDRED = new BigDecimal("100.00");
    private final List<DaysPastDue.Installment> schedule = List.of(
            new DaysPastDue.Installment(1, LocalDate.of(2024, 4, 15), HUNDRED),
            new DaysPastDue.Installment(2, LocalDate.of(2024, 5, 15), HUNDRED),
            new DaysPastDue.Installment(3, LocalDate.of(2024, 6, 15), HUNDRED),
            new DaysPastDue.Installment(4, LocalDate.of(2024, 7, 15), HUNDRED));

    @Test
    void countsFromOldestUnpaidInstallment() {
        assertThat(DaysPastDue.compute(schedule, Map.of(1, HUNDRED), CUTOFF)).isEqualTo(46);
    }

    @Test
    void partialPaymentKeepsInstallmentUnpaid() {
        assertThat(DaysPastDue.compute(schedule, Map.of(1, new BigDecimal("99.99")), CUTOFF)).isEqualTo(76);
    }

    @Test
    void currentLoanAndFutureInstallmentsAreZero() {
        assertThat(DaysPastDue.compute(schedule, Map.of(1, HUNDRED, 2, HUNDRED, 3, HUNDRED), CUTOFF)).isZero();
    }

    @Test
    void installmentDueOnCutoffIsNotYetLate() {
        var dueToday = List.of(new DaysPastDue.Installment(1, CUTOFF, HUNDRED));
        assertThat(DaysPastDue.compute(dueToday, Map.of(), CUTOFF)).isZero();
    }
}
