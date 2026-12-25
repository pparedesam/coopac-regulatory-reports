package dev.pparedes.coopacreports.application;

import dev.pparedes.coopacreports.domain.ValidationIssue;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Load port: the reporting mart, keyed by period. */
public interface ReportingMart {

    /** Deletes everything stored for the period and loads the new result. Must run in one transaction. */
    void replacePeriod(PortfolioResult result, List<OutputFile> files, Instant executedAt);

    Optional<RunSummary> findSummary(String period);

    List<ValidationIssue> findIssues(String period);
}
