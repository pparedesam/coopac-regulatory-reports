package dev.pparedes.coopacreports.application;

import dev.pparedes.coopacreports.domain.PortfolioIndicators.CategoryBreakdown;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** What the mart knows about a period after a run. */
public record RunSummary(
        String period,
        LocalDate cutoffDate,
        String status,
        int runCount,
        int loanCount,
        int debtorCount,
        int excludedLoanCount,
        BigDecimal totalBalance,
        BigDecimal overdueBalance,
        BigDecimal totalProvision,
        BigDecimal nplRatio,
        BigDecimal coverageRatio,
        int errorCount,
        int warningCount,
        Instant executedAt,
        List<CategoryBreakdown> byCategory,
        List<FileInfo> files) {

    public record FileInfo(String name, String kind, long sizeBytes, String sha256) {
    }
}
