package dev.pparedes.coopacreports.domain;

import java.math.BigDecimal;

/** A loan after transformation: classified, aligned and provisioned. */
public record ClassifiedLoan(
        long loanId,
        String loanNumber,
        long debtorId,
        String docType,
        String docNumber,
        String debtorName,
        CreditType creditType,
        BigDecimal balance,
        int daysPastDue,
        RiskCategory ownCategory,
        RiskCategory alignedCategory,
        BigDecimal coveredAmount,
        BigDecimal provision,
        boolean overdue) {
}
