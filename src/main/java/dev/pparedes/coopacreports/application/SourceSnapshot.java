package dev.pparedes.coopacreports.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Raw rows extracted from the core-banking source as of a cutoff date. */
public record SourceSnapshot(
        List<Debtor> debtors,
        List<Loan> loans,
        List<Installment> installments,
        List<Payment> payments,
        List<Collateral> collaterals) {

    public record Debtor(long debtorId, String docType, String docNumber, String fullName) {
    }

    public record Loan(long loanId, String loanNumber, long debtorId, String productCode,
                       LocalDate disbursementDate, LocalDate maturityDate, BigDecimal disbursedAmount) {
    }

    public record Installment(long loanId, int number, LocalDate dueDate, BigDecimal principalDue) {
    }

    public record Payment(long loanId, int installmentNumber, LocalDate paymentDate, BigDecimal principalPaid) {
    }

    public record Collateral(long loanId, String type, boolean preferred, BigDecimal appraisedValue) {
    }
}
