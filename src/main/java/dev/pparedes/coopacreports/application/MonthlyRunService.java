package dev.pparedes.coopacreports.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Orchestrates one monthly run: extract, transform, write files to a staging directory,
 * replace the period in the mart in a single transaction, then publish the files.
 * A failed run leaves the previously published period untouched.
 */
public class MonthlyRunService {

    private static final Logger log = LoggerFactory.getLogger(MonthlyRunService.class);

    private final CoreBankingSource source;
    private final PortfolioTransformer transformer;
    private final ReportFileGenerator fileGenerator;
    private final ReportingMart mart;
    private final TransactionTemplate transaction;
    private final Path outputRoot;
    private final Clock clock;
    private final Set<String> running = ConcurrentHashMap.newKeySet();

    public MonthlyRunService(CoreBankingSource source, PortfolioTransformer transformer,
                             ReportFileGenerator fileGenerator, ReportingMart mart,
                             TransactionTemplate transaction, Path outputRoot, Clock clock) {
        this.source = source;
        this.transformer = transformer;
        this.fileGenerator = fileGenerator;
        this.mart = mart;
        this.transaction = transaction;
        this.outputRoot = outputRoot;
        this.clock = clock;
    }

    public RunSummary run(ReportingPeriod period) {
        if (period.cutoffDate().isAfter(LocalDate.now(clock).minusDays(1))) {
            throw new InvalidPeriodException("Period " + period + " is not closed yet (cutoff " + period.cutoffDate() + ")");
        }
        if (!running.add(period.code())) {
            throw new RunInProgressException(period.code());
        }
        Path staging = null;
        try {
            long start = System.nanoTime();
            SourceSnapshot snapshot = source.extract(period.cutoffDate());
            PortfolioResult result = transformer.transform(period, snapshot);

            Files.createDirectories(outputRoot);
            staging = Files.createTempDirectory(outputRoot, ".staging-" + period.code() + "-");
            List<OutputFile> files = fileGenerator.generate(result, staging);
            Instant executedAt = Instant.now(clock);
            transaction.executeWithoutResult(status -> mart.replacePeriod(result, files, executedAt));
            publish(staging, periodDirectory(period.code()));
            staging = null;

            log.info("Period {} loaded: {} loans, {} excluded, {} issues in {} ms", period,
                    result.loans().size(), result.excludedLoans(), result.issues().size(),
                    (System.nanoTime() - start) / 1_000_000);
            return mart.findSummary(period.code()).orElseThrow();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not write report files for period " + period, e);
        } finally {
            running.remove(period.code());
            if (staging != null) {
                deleteRecursively(staging);
            }
        }
    }

    public RunSummary summary(String period) {
        ReportingPeriod parsed = ReportingPeriod.parse(period);
        return mart.findSummary(parsed.code())
                .orElseThrow(() -> new PeriodNotFoundException("Period " + period + " has not been run"));
    }

    public Path file(String period, String fileName) {
        RunSummary summary = summary(period);
        Optional<RunSummary.FileInfo> info = summary.files().stream()
                .filter(f -> f.name().equals(fileName)).findFirst();
        Path path = periodDirectory(summary.period()).resolve(fileName);
        if (info.isEmpty() || !Files.isRegularFile(path)) {
            throw new PeriodNotFoundException("File " + fileName + " not found for period " + period);
        }
        return path;
    }

    public Path periodDirectory(String period) {
        return outputRoot.resolve(period);
    }

    private static void publish(Path staging, Path target) throws IOException {
        if (Files.exists(target)) {
            deleteRecursively(target);
        }
        Files.move(staging, target, StandardCopyOption.ATOMIC_MOVE);
    }

    private static void deleteRecursively(Path root) {
        try {
            Files.walkFileTree(root, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                    Files.delete(file);
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult postVisitDirectory(Path dir, IOException exc) throws IOException {
                    Files.delete(dir);
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            throw new UncheckedIOException("Could not delete " + root, e);
        }
    }
}
