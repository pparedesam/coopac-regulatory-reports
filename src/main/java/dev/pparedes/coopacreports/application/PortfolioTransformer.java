package dev.pparedes.coopacreports.application;

import dev.pparedes.coopacreports.domain.ClassificationPolicy;
import dev.pparedes.coopacreports.domain.ClassifiedLoan;
import dev.pparedes.coopacreports.domain.CreditType;
import dev.pparedes.coopacreports.domain.DaysPastDue;
import dev.pparedes.coopacreports.domain.DebtorAlignment;
import dev.pparedes.coopacreports.domain.DocumentRules;
import dev.pparedes.coopacreports.domain.IssueCode;
import dev.pparedes.coopacreports.domain.Money;
import dev.pparedes.coopacreports.domain.OverduePolicy;
import dev.pparedes.coopacreports.domain.PortfolioIndicators;
import dev.pparedes.coopacreports.domain.ProvisionPolicy;
import dev.pparedes.coopacreports.domain.RiskCategory;
import dev.pparedes.coopacreports.domain.ValidationIssue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Transform step: validates source rows, computes days past due, classifies each loan,
 * aligns debtors to their worst classification, provisions and aggregates indicators.
 * Pure function of its input, so it is unit-testable without a database.
 */
public class PortfolioTransformer {

    private final ClassificationPolicy classification;
    private final ProvisionPolicy provisions;
    private final OverduePolicy overdue;

    public PortfolioTransformer(ClassificationPolicy classification, ProvisionPolicy provisions,
                                OverduePolicy overdue) {
        this.classification = classification;
        this.provisions = provisions;
        this.overdue = overdue;
    }

    /** Loan state before debtor alignment. */
    private record Staged(SourceSnapshot.Loan loan, SourceSnapshot.Debtor debtor, CreditType type,
                          BigDecimal balance, int dpd, RiskCategory own, BigDecimal preferredCollateral) {
    }

    public PortfolioResult transform(ReportingPeriod period, SourceSnapshot source) {
        LocalDate cutoff = period.cutoffDate();
        List<ValidationIssue> issues = new ArrayList<>();
        Map<Long, SourceSnapshot.Debtor> debtors = source.debtors().stream()
                .collect(Collectors.toMap(SourceSnapshot.Debtor::debtorId, d -> d));
        Map<Long, List<SourceSnapshot.Installment>> installments = source.installments().stream()
                .collect(Collectors.groupingBy(SourceSnapshot.Installment::loanId));
        Map<Long, List<SourceSnapshot.Payment>> payments = source.payments().stream()
                .filter(p -> !p.paymentDate().isAfter(cutoff))
                .collect(Collectors.groupingBy(SourceSnapshot.Payment::loanId));
        Map<Long, List<SourceSnapshot.Collateral>> collaterals = source.collaterals().stream()
                .collect(Collectors.groupingBy(SourceSnapshot.Collateral::loanId));

        Map<Long, Boolean> debtorReportable = new HashMap<>();
        for (SourceSnapshot.Debtor debtor : source.debtors()) {
            Optional<IssueCode> docIssue = DocumentRules.check(debtor.docType(), debtor.docNumber());
            docIssue.ifPresent(code -> issues.add(new ValidationIssue(code, "DEBTOR", "D-" + debtor.debtorId(),
                    "Debtor document type '%s' number '%s' is not reportable"
                            .formatted(nullToEmpty(debtor.docType()), nullToEmpty(debtor.docNumber())))));
            debtorReportable.put(debtor.debtorId(), docIssue.isEmpty());
        }

        List<Staged> staged = new ArrayList<>();
        int excluded = 0;
        List<SourceSnapshot.Loan> loans = source.loans().stream()
                .filter(l -> !l.disbursementDate().isAfter(cutoff))
                .sorted(Comparator.comparing(SourceSnapshot.Loan::loanNumber))
                .toList();
        for (SourceSnapshot.Loan loan : loans) {
            List<SourceSnapshot.Payment> loanPayments = payments.getOrDefault(loan.loanId(), List.of());
            BigDecimal paid = loanPayments.stream().map(SourceSnapshot.Payment::principalPaid)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal balance = Money.of(loan.disbursedAmount().subtract(paid));
            if (balance.signum() == 0) {
                continue; // fully repaid before cutoff: not part of the portfolio
            }
            List<ValidationIssue> loanIssues = validateLoan(loan, loanPayments, balance);
            Optional<CreditType> type = CreditType.fromSourceCode(loan.productCode());
            if (type.isEmpty()) {
                loanIssues.add(loanIssue(IssueCode.UNKNOWN_CREDIT_TYPE, loan,
                        "Unknown product code '" + loan.productCode() + "'"));
            }
            BigDecimal preferred = preferredCollateral(loan, collaterals.getOrDefault(loan.loanId(), List.of()),
                    loanIssues);
            issues.addAll(loanIssues);
            boolean blocked = loanIssues.stream().anyMatch(ValidationIssue::blocking)
                    || !debtorReportable.getOrDefault(loan.debtorId(), false);
            if (blocked) {
                excluded++;
                continue;
            }
            int dpd = DaysPastDue.compute(toDomain(installments.getOrDefault(loan.loanId(), List.of())),
                    paidByInstallment(loanPayments), cutoff);
            staged.add(new Staged(loan, debtors.get(loan.debtorId()), type.get(), balance, dpd,
                    classification.classify(type.get(), dpd), preferred));
        }

        Map<Long, RiskCategory> worst = DebtorAlignment.worstByDebtor(staged, s -> s.loan().debtorId(), Staged::own);
        List<ClassifiedLoan> classified = staged.stream().map(s -> {
            RiskCategory aligned = worst.get(s.loan().debtorId());
            ProvisionPolicy.Provision provision = provisions.calculate(s.type(), aligned, s.balance(),
                    s.preferredCollateral());
            return new ClassifiedLoan(s.loan().loanId(), s.loan().loanNumber(), s.debtor().debtorId(),
                    s.debtor().docType().trim(), s.debtor().docNumber().trim(), s.debtor().fullName(), s.type(),
                    s.balance(), s.dpd(), s.own(), aligned, provision.coveredAmount(), provision.amount(),
                    overdue.isOverdue(s.type(), s.dpd()));
        }).toList();

        return new PortfolioResult(period, classified, List.copyOf(issues), excluded,
                PortfolioIndicators.of(classified));
    }

    private static List<ValidationIssue> validateLoan(SourceSnapshot.Loan loan, List<SourceSnapshot.Payment> payments,
                                                      BigDecimal balance) {
        List<ValidationIssue> issues = new ArrayList<>();
        if (balance.signum() < 0) {
            issues.add(loanIssue(IssueCode.NEGATIVE_BALANCE, loan,
                    "Principal paid exceeds disbursed amount; balance " + balance.toPlainString()));
        }
        if (loan.maturityDate().isBefore(loan.disbursementDate())) {
            issues.add(loanIssue(IssueCode.INCONSISTENT_DATES, loan,
                    "Maturity %s precedes disbursement %s".formatted(loan.maturityDate(), loan.disbursementDate())));
        } else if (payments.stream().anyMatch(p -> p.paymentDate().isBefore(loan.disbursementDate()))) {
            issues.add(loanIssue(IssueCode.INCONSISTENT_DATES, loan,
                    "Payment dated before disbursement " + loan.disbursementDate()));
        }
        return issues;
    }

    private static BigDecimal preferredCollateral(SourceSnapshot.Loan loan, List<SourceSnapshot.Collateral> collaterals,
                                                  List<ValidationIssue> issues) {
        BigDecimal total = BigDecimal.ZERO;
        for (SourceSnapshot.Collateral c : collaterals) {
            if (!c.preferred()) continue;
            if (c.appraisedValue() == null || c.appraisedValue().signum() <= 0) {
                issues.add(loanIssue(IssueCode.PREFERRED_COLLATERAL_WITHOUT_VALUE, loan,
                        "Preferred collateral '" + c.type() + "' has no appraised value; treated as uncovered"));
            } else {
                total = total.add(c.appraisedValue());
            }
        }
        return Money.of(total);
    }

    private static List<DaysPastDue.Installment> toDomain(List<SourceSnapshot.Installment> installments) {
        return installments.stream()
                .map(i -> new DaysPastDue.Installment(i.number(), i.dueDate(), i.principalDue()))
                .toList();
    }

    private static Map<Integer, BigDecimal> paidByInstallment(List<SourceSnapshot.Payment> payments) {
        return payments.stream().collect(Collectors.groupingBy(SourceSnapshot.Payment::installmentNumber,
                Collectors.reducing(BigDecimal.ZERO, SourceSnapshot.Payment::principalPaid, BigDecimal::add)));
    }

    private static ValidationIssue loanIssue(IssueCode code, SourceSnapshot.Loan loan, String message) {
        return new ValidationIssue(code, "LOAN", loan.loanNumber(), message);
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
