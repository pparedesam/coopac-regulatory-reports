package dev.pparedes.coopacreports.infrastructure.jdbc;

import dev.pparedes.coopacreports.application.OutputFile;
import dev.pparedes.coopacreports.application.PortfolioResult;
import dev.pparedes.coopacreports.application.ReportingMart;
import dev.pparedes.coopacreports.application.RunSummary;
import dev.pparedes.coopacreports.domain.ClassifiedLoan;
import dev.pparedes.coopacreports.domain.IssueCode;
import dev.pparedes.coopacreports.domain.Money;
import dev.pparedes.coopacreports.domain.PortfolioIndicators;
import dev.pparedes.coopacreports.domain.PortfolioIndicators.CategoryBreakdown;
import dev.pparedes.coopacreports.domain.RiskCategory;
import dev.pparedes.coopacreports.domain.ValidationIssue;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Reporting mart on plain JDBC with batch inserts. */
public class JdbcReportingMart implements ReportingMart {

    private static final List<String> PERIOD_TABLES = List.of(
            "mart.loan_classification", "mart.validation_issue", "mart.report_file", "mart.report_run");

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcReportingMart(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void replacePeriod(PortfolioResult result, List<OutputFile> files, Instant executedAt) {
        String period = result.period().code();
        MapSqlParameterSource byPeriod = new MapSqlParameterSource("period", period);
        Integer previousRuns = jdbc.query("SELECT run_count FROM mart.report_run WHERE period = :period", byPeriod,
                rs -> rs.next() ? rs.getInt(1) : 0);
        for (String table : PERIOD_TABLES) {
            jdbc.update("DELETE FROM " + table + " WHERE period = :period", byPeriod);
        }

        PortfolioIndicators ind = result.indicators();
        jdbc.update("""
                INSERT INTO mart.report_run (period, cutoff_date, status, run_count, loan_count, debtor_count,
                    excluded_loan_count, total_balance, overdue_balance, total_provision, npl_ratio, coverage_ratio,
                    error_count, warning_count, executed_at)
                VALUES (:period, :cutoff, :status, :runCount, :loans, :debtors, :excluded, :total, :overdue,
                    :provision, :npl, :coverage, :errors, :warnings, :executedAt)
                """, new MapSqlParameterSource()
                .addValue("period", period)
                .addValue("cutoff", result.period().cutoffDate())
                .addValue("status", result.errorCount() > 0 ? "COMPLETED_WITH_ERRORS" : "COMPLETED")
                .addValue("runCount", previousRuns + 1)
                .addValue("loans", ind.loanCount())
                .addValue("debtors", ind.debtorCount())
                .addValue("excluded", result.excludedLoans())
                .addValue("total", ind.totalBalance())
                .addValue("overdue", ind.overdueBalance())
                .addValue("provision", ind.totalProvision())
                .addValue("npl", ind.nplRatio())
                .addValue("coverage", ind.coverageRatio())
                .addValue("errors", result.errorCount())
                .addValue("warnings", result.warningCount())
                .addValue("executedAt", Timestamp.from(executedAt)));

        jdbc.batchUpdate("""
                INSERT INTO mart.loan_classification (period, loan_id, loan_number, debtor_id, doc_type, doc_number,
                    debtor_name, credit_type, balance, days_past_due, own_category, aligned_category, covered_amount,
                    provision_amount, overdue)
                VALUES (:period, :loanId, :loanNumber, :debtorId, :docType, :docNumber, :debtorName, :creditType,
                    :balance, :dpd, :own, :aligned, :covered, :provision, :overdue)
                """, result.loans().stream().map(l -> loanParams(period, l)).toArray(SqlParameterSource[]::new));

        List<SqlParameterSource> issues = new ArrayList<>();
        int seq = 0;
        for (ValidationIssue issue : result.issues()) {
            issues.add(new MapSqlParameterSource()
                    .addValue("period", period).addValue("seq", ++seq)
                    .addValue("severity", issue.severity().name()).addValue("code", issue.code().name())
                    .addValue("entity", issue.entity()).addValue("reference", truncate(issue.reference(), 40))
                    .addValue("message", truncate(issue.message(), 255)));
        }
        jdbc.batchUpdate("""
                INSERT INTO mart.validation_issue (period, seq, severity, code, entity, reference, message)
                VALUES (:period, :seq, :severity, :code, :entity, :reference, :message)
                """, issues.toArray(SqlParameterSource[]::new));

        jdbc.batchUpdate("""
                INSERT INTO mart.report_file (period, file_name, kind, size_bytes, sha256)
                VALUES (:period, :name, :kind, :size, :sha)
                """, files.stream().map(f -> new MapSqlParameterSource()
                .addValue("period", period).addValue("name", f.name()).addValue("kind", f.kind())
                .addValue("size", f.sizeBytes()).addValue("sha", f.sha256())).toArray(SqlParameterSource[]::new));
    }

    @Override
    public Optional<RunSummary> findSummary(String period) {
        MapSqlParameterSource byPeriod = new MapSqlParameterSource("period", period);
        List<CategoryBreakdown> breakdown = categoryBreakdown(byPeriod);
        List<RunSummary.FileInfo> files = jdbc.query(
                "SELECT file_name, kind, size_bytes, sha256 FROM mart.report_file WHERE period = :period ORDER BY file_name",
                byPeriod, (rs, i) -> new RunSummary.FileInfo(rs.getString("file_name"), rs.getString("kind"),
                        rs.getLong("size_bytes"), rs.getString("sha256")));
        return jdbc.query("SELECT * FROM mart.report_run WHERE period = :period", byPeriod,
                (rs, i) -> new RunSummary(
                        rs.getString("period"),
                        rs.getObject("cutoff_date", LocalDate.class),
                        rs.getString("status"),
                        rs.getInt("run_count"),
                        rs.getInt("loan_count"),
                        rs.getInt("debtor_count"),
                        rs.getInt("excluded_loan_count"),
                        rs.getBigDecimal("total_balance"),
                        rs.getBigDecimal("overdue_balance"),
                        rs.getBigDecimal("total_provision"),
                        rs.getBigDecimal("npl_ratio"),
                        rs.getBigDecimal("coverage_ratio"),
                        rs.getInt("error_count"),
                        rs.getInt("warning_count"),
                        rs.getTimestamp("executed_at").toInstant(),
                        breakdown,
                        files)).stream().findFirst();
    }

    @Override
    public List<ValidationIssue> findIssues(String period) {
        return jdbc.query("SELECT code, entity, reference, message FROM mart.validation_issue "
                        + "WHERE period = :period ORDER BY seq", new MapSqlParameterSource("period", period),
                (rs, i) -> new ValidationIssue(IssueCode.valueOf(rs.getString("code")), rs.getString("entity"),
                        rs.getString("reference"), rs.getString("message")));
    }

    private List<CategoryBreakdown> categoryBreakdown(MapSqlParameterSource byPeriod) {
        Map<RiskCategory, CategoryBreakdown> rows = new EnumMap<>(RiskCategory.class);
        jdbc.query("""
                SELECT aligned_category, COUNT(*) AS loans, COUNT(DISTINCT debtor_id) AS debtors,
                       SUM(balance) AS balance, SUM(provision_amount) AS provision
                  FROM mart.loan_classification WHERE period = :period GROUP BY aligned_category
                """, byPeriod, rs -> {
            RiskCategory category = RiskCategory.valueOf(rs.getString("aligned_category"));
            rows.put(category, new CategoryBreakdown(category, rs.getInt("loans"), rs.getInt("debtors"),
                    Money.of(rs.getBigDecimal("balance")), Money.of(rs.getBigDecimal("provision"))));
        });
        List<CategoryBreakdown> all = new ArrayList<>();
        for (RiskCategory category : RiskCategory.values()) {
            all.add(rows.getOrDefault(category, new CategoryBreakdown(category, 0, 0, Money.ZERO, Money.ZERO)));
        }
        return all;
    }

    private static MapSqlParameterSource loanParams(String period, ClassifiedLoan l) {
        return new MapSqlParameterSource()
                .addValue("period", period).addValue("loanId", l.loanId()).addValue("loanNumber", l.loanNumber())
                .addValue("debtorId", l.debtorId()).addValue("docType", l.docType()).addValue("docNumber", l.docNumber())
                .addValue("debtorName", l.debtorName()).addValue("creditType", l.creditType().name())
                .addValue("balance", l.balance()).addValue("dpd", l.daysPastDue())
                .addValue("own", l.ownCategory().name()).addValue("aligned", l.alignedCategory().name())
                .addValue("covered", l.coveredAmount()).addValue("provision", l.provision())
                .addValue("overdue", l.overdue());
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }
}
