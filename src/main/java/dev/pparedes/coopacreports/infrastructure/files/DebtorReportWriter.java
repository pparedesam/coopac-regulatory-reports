package dev.pparedes.coopacreports.infrastructure.files;

import dev.pparedes.coopacreports.application.PortfolioResult;
import dev.pparedes.coopacreports.domain.ClassifiedLoan;
import dev.pparedes.coopacreports.domain.PortfolioIndicators;
import dev.pparedes.coopacreports.infrastructure.config.CoopacProperties;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Credit debtors report: header, one detail per loan, trailer with control totals.
 * SBS-style layout, configurable through {@code coopac.layout}.
 */
public class DebtorReportWriter {

    private final CoopacProperties properties;
    private final CoopacProperties.Layout layout;
    private final FixedWidthRecordFormatter formatter;

    public DebtorReportWriter(CoopacProperties properties) {
        this.properties = properties;
        this.layout = properties.layout();
        this.formatter = new FixedWidthRecordFormatter(layout.recordLength());
        formatter.validate("header", layout.header());
        formatter.validate("detail", layout.detail());
        formatter.validate("trailer", layout.trailer());
    }

    public String fileName(String period) {
        return "RCD_%s_%s.txt".formatted(properties.entityCode(), period);
    }

    public Path write(PortfolioResult result, Path directory) throws IOException {
        Path file = directory.resolve(fileName(result.period().code()));
        String eol = layout.lineSeparator().value();
        try (BufferedWriter out = Files.newBufferedWriter(file, StandardCharsets.US_ASCII)) {
            Map<String, Object> header = new LinkedHashMap<>();
            header.put("recordType", "0");
            header.put("entityCode", properties.entityCode());
            header.put("reportCode", properties.reportCode());
            header.put("period", result.period().code());
            header.put("cutoffDate", result.period().cutoffDate());
            header.put("currency", "PEN");
            out.write(formatter.format(layout.header(), header));
            out.write(eol);

            int sequence = 0;
            for (ClassifiedLoan loan : result.loans()) {
                Map<String, Object> detail = new LinkedHashMap<>();
                detail.put("recordType", "1");
                detail.put("sequence", ++sequence);
                detail.put("docType", loan.docType());
                detail.put("docNumber", loan.docNumber());
                detail.put("debtorName", loan.debtorName());
                detail.put("loanNumber", loan.loanNumber());
                detail.put("creditTypeCode", layout.creditTypeCodes().get(loan.creditType()));
                detail.put("daysPastDue", loan.daysPastDue());
                detail.put("ownCategory", loan.ownCategory().code());
                detail.put("alignedCategory", loan.alignedCategory().code());
                detail.put("balance", loan.balance());
                detail.put("coveredAmount", loan.coveredAmount());
                detail.put("provision", loan.provision());
                out.write(formatter.format(layout.detail(), detail));
                out.write(eol);
            }

            PortfolioIndicators totals = result.indicators();
            Map<String, Object> trailer = new LinkedHashMap<>();
            trailer.put("recordType", "9");
            trailer.put("detailCount", sequence);
            trailer.put("debtorCount", totals.debtorCount());
            trailer.put("totalBalance", totals.totalBalance());
            trailer.put("totalCovered", totals.totalCovered());
            trailer.put("totalProvision", totals.totalProvision());
            out.write(formatter.format(layout.trailer(), trailer));
            out.write(eol);
        }
        return file;
    }
}
