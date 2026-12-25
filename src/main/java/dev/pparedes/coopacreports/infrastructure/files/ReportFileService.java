package dev.pparedes.coopacreports.infrastructure.files;

import dev.pparedes.coopacreports.application.OutputFile;
import dev.pparedes.coopacreports.application.PortfolioResult;
import dev.pparedes.coopacreports.application.ReportFileGenerator;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

/** Produces the three period files and fingerprints them with SHA-256. */
public class ReportFileService implements ReportFileGenerator {

    private final DebtorReportWriter debtorReport;
    private final ExcelSummaryWriter excelSummary;
    private final ValidationReportWriter validationReport;

    public ReportFileService(DebtorReportWriter debtorReport, ExcelSummaryWriter excelSummary,
                             ValidationReportWriter validationReport) {
        this.debtorReport = debtorReport;
        this.excelSummary = excelSummary;
        this.validationReport = validationReport;
    }

    @Override
    public List<OutputFile> generate(PortfolioResult result, Path directory) {
        try {
            return List.of(
                    describe(debtorReport.write(result, directory), "DEBTORS_REPORT"),
                    describe(excelSummary.write(result, directory), "EXCEL_SUMMARY"),
                    describe(validationReport.write(result, directory), "VALIDATION_REPORT"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static OutputFile describe(Path file, String kind) throws IOException {
        return new OutputFile(file.getFileName().toString(), kind, file, Files.size(file), sha256(file));
    }

    static String sha256(Path file) throws IOException {
        try (InputStream in = new DigestInputStream(Files.newInputStream(file), MessageDigest.getInstance("SHA-256"))) {
            in.transferTo(java.io.OutputStream.nullOutputStream());
            return HexFormat.of().formatHex(((DigestInputStream) in).getMessageDigest().digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
