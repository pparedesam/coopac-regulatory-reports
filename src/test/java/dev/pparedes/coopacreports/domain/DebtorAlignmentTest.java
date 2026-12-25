package dev.pparedes.coopacreports.domain;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DebtorAlignmentTest {

    record LoanStub(long debtorId, RiskCategory category) {
    }

    @Test
    void everyDebtorTakesItsWorstClassification() {
        List<LoanStub> loans = List.of(
                new LoanStub(1, RiskCategory.NORMAL),
                new LoanStub(1, RiskCategory.DUDOSO),
                new LoanStub(1, RiskCategory.CPP),
                new LoanStub(2, RiskCategory.CPP),
                new LoanStub(2, RiskCategory.CPP),
                new LoanStub(3, RiskCategory.NORMAL));

        Map<Long, RiskCategory> aligned = DebtorAlignment.worstByDebtor(loans, LoanStub::debtorId, LoanStub::category);

        assertThat(aligned).containsExactlyInAnyOrderEntriesOf(Map.of(
                1L, RiskCategory.DUDOSO, 2L, RiskCategory.CPP, 3L, RiskCategory.NORMAL));
    }

    @Test
    void worstIsOrderIndependent() {
        assertThat(RiskCategory.worst(RiskCategory.PERDIDA, RiskCategory.NORMAL)).isEqualTo(RiskCategory.PERDIDA);
        assertThat(RiskCategory.worst(RiskCategory.NORMAL, RiskCategory.PERDIDA)).isEqualTo(RiskCategory.PERDIDA);
    }
}
