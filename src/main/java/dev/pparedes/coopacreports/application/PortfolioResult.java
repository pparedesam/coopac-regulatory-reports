package dev.pparedes.coopacreports.application;

import dev.pparedes.coopacreports.domain.ClassifiedLoan;
import dev.pparedes.coopacreports.domain.PortfolioIndicators;
import dev.pparedes.coopacreports.domain.ValidationIssue;

import java.util.List;

/** Output of the transform step. */
public record PortfolioResult(
        ReportingPeriod period,
        List<ClassifiedLoan> loans,
        List<ValidationIssue> issues,
        int excludedLoans,
        PortfolioIndicators indicators) {

    public long errorCount() {
        return issues.stream().filter(ValidationIssue::blocking).count();
    }

    public long warningCount() {
        return issues.size() - errorCount();
    }
}
