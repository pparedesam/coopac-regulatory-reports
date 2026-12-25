package dev.pparedes.coopacreports.api;

import dev.pparedes.coopacreports.api.dto.FileResponse;
import dev.pparedes.coopacreports.api.dto.ValidationIssueResponse;
import dev.pparedes.coopacreports.application.MonthlyRunService;
import dev.pparedes.coopacreports.application.ReportingMart;
import dev.pparedes.coopacreports.application.ReportingPeriod;
import dev.pparedes.coopacreports.application.RunSummary;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.file.Path;
import java.util.List;

@RestController
@RequestMapping("/api/v1/periods/{period}")
@Tag(name = "Periods", description = "Monthly regulatory runs")
public class PeriodController {

    private final MonthlyRunService runService;
    private final ReportingMart mart;

    public PeriodController(MonthlyRunService runService, ReportingMart mart) {
        this.runService = runService;
        this.mart = mart;
    }

    @PostMapping("/run")
    @Operation(summary = "Run (or rerun) the period: extract, transform, load and generate files. Replaces previous results.")
    public RunSummary run(@PathVariable String period) {
        return runService.run(ReportingPeriod.parse(period));
    }

    @GetMapping
    @Operation(summary = "Run summary: indicators, portfolio by classification and files")
    public RunSummary summary(@PathVariable String period) {
        return runService.summary(period);
    }

    @GetMapping("/validation-issues")
    @Operation(summary = "Data-quality issues found in the source for the period")
    public List<ValidationIssueResponse> issues(@PathVariable String period,
                                                @RequestParam(required = false) String severity) {
        RunSummary summary = runService.summary(period);
        return mart.findIssues(summary.period()).stream()
                .filter(i -> severity == null || i.severity().name().equalsIgnoreCase(severity))
                .map(ValidationIssueResponse::from)
                .toList();
    }

    @GetMapping("/files")
    @Operation(summary = "Output files of the period")
    public List<FileResponse> files(@PathVariable String period) {
        RunSummary summary = runService.summary(period);
        return summary.files().stream()
                .map(f -> new FileResponse(f.name(), f.kind(), f.sizeBytes(), f.sha256(),
                        "/api/v1/periods/%s/files/%s".formatted(summary.period(), f.name())))
                .toList();
    }

    @GetMapping("/files/{fileName:.+}")
    @Operation(summary = "Download an output file")
    public ResponseEntity<Resource> download(@PathVariable String period, @PathVariable String fileName) {
        Path path = runService.file(period, fileName);
        return ResponseEntity.ok()
                .contentType(mediaType(fileName))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(fileName).build().toString())
                .body(new FileSystemResource(path));
    }

    private static MediaType mediaType(String fileName) {
        if (fileName.endsWith(".xlsx")) {
            return MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        }
        if (fileName.endsWith(".csv")) {
            return MediaType.parseMediaType("text/csv");
        }
        return MediaType.TEXT_PLAIN;
    }
}
