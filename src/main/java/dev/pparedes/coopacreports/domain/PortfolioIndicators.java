package dev.pparedes.coopacreports.domain;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Portfolio indicators for a period.
 *
 * @param nplRatio      overdue balance / total balance (morosidad), scale 4
 * @param coverageRatio total provisions / overdue balance, scale 4; null when nothing is overdue
 */
public record PortfolioIndicators(
        int loanCount,
        int debtorCount,
        BigDecimal totalBalance,
        BigDecimal overdueBalance,
        BigDecimal totalCovered,
        BigDecimal totalProvision,
        BigDecimal nplRatio,
        BigDecimal coverageRatio,
        List<CategoryBreakdown> byCategory) {

    public record CategoryBreakdown(RiskCategory category, int loans, int debtors,
                                    BigDecimal balance, BigDecimal provision) {
    }

    public static PortfolioIndicators of(List<ClassifiedLoan> loans) {
        BigDecimal total = Money.ZERO;
        BigDecimal overdue = Money.ZERO;
        BigDecimal covered = Money.ZERO;
        BigDecimal provision = Money.ZERO;
        Set<Long> debtors = new HashSet<>();
        Map<RiskCategory, List<ClassifiedLoan>> grouped = new EnumMap<>(RiskCategory.class);
        for (ClassifiedLoan loan : loans) {
            total = total.add(loan.balance());
            covered = covered.add(loan.coveredAmount());
            provision = provision.add(loan.provision());
            if (loan.overdue()) {
                overdue = overdue.add(loan.balance());
            }
            debtors.add(loan.debtorId());
            grouped.computeIfAbsent(loan.alignedCategory(), c -> new ArrayList<>()).add(loan);
        }
        List<CategoryBreakdown> breakdown = new ArrayList<>();
        for (RiskCategory category : RiskCategory.values()) {
            List<ClassifiedLoan> group = grouped.getOrDefault(category, List.of());
            breakdown.add(new CategoryBreakdown(category, group.size(),
                    (int) group.stream().map(ClassifiedLoan::debtorId).distinct().count(),
                    group.stream().map(ClassifiedLoan::balance).reduce(Money.ZERO, BigDecimal::add),
                    group.stream().map(ClassifiedLoan::provision).reduce(Money.ZERO, BigDecimal::add)));
        }
        BigDecimal npl = Money.ratio(overdue, total);
        return new PortfolioIndicators(loans.size(), debtors.size(), total, overdue, covered, provision,
                npl == null ? BigDecimal.ZERO.setScale(4) : npl, Money.ratio(provision, overdue),
                List.copyOf(breakdown));
    }
}
