package dev.pparedes.coopacreports.infrastructure.files;

import dev.pparedes.coopacreports.application.PortfolioResult;
import dev.pparedes.coopacreports.domain.ValidationIssue;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** CSV listing every data-quality issue found in the source for the period. */
public class ValidationReportWriter {

    public String fileName(String period) {
        return "validation-report-%s.csv".formatted(period);
    }

    public Path write(PortfolioResult result, Path directory) throws IOException {
        Path file = directory.resolve(fileName(result.period().code()));
        try (BufferedWriter out = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            out.write("severity,code,entity,reference,message\n");
            for (ValidationIssue issue : result.issues()) {
                out.write(String.join(",", issue.severity().name(), issue.code().name(), issue.entity(),
                        csv(issue.reference()), csv(issue.message())));
                out.write('\n');
            }
        }
        return file;
    }

    static String csv(String value) {
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return '"' + value.replace("\"", "\"\"") + '"';
        }
        return value;
    }
}
