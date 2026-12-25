package dev.pparedes.coopacreports.infrastructure.cli;

import dev.pparedes.coopacreports.application.MonthlyRunService;
import dev.pparedes.coopacreports.application.ReportingPeriod;
import dev.pparedes.coopacreports.application.RunSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * Batch entry point for schedulers (cron, Kubernetes CronJob):
 * {@code java -jar app.jar --run-period=202406 --spring.main.web-application-type=none}.
 * Exits with 0 on success, 2 when the run completed with data-quality errors, 1 on failure.
 */
public class RunPeriodCommand implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(RunPeriodCommand.class);

    private final MonthlyRunService runService;
    private final ConfigurableApplicationContext context;

    public RunPeriodCommand(MonthlyRunService runService, ConfigurableApplicationContext context) {
        this.runService = runService;
        this.context = context;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!args.containsOption("run-period")) {
            return;
        }
        String period = args.getOptionValues("run-period").get(0);
        int exitCode;
        try {
            RunSummary summary = runService.run(ReportingPeriod.parse(period));
            log.info("Period {} {}: loans={} balance={} provisions={} npl={} coverage={} errors={} files={}",
                    summary.period(), summary.status(), summary.loanCount(), summary.totalBalance(),
                    summary.totalProvision(), summary.nplRatio(), summary.coverageRatio(), summary.errorCount(),
                    runService.periodDirectory(summary.period()).toAbsolutePath());
            exitCode = summary.errorCount() > 0 ? 2 : 0;
        } catch (RuntimeException e) {
            log.error("Run for period {} failed: {}", period, e.getMessage(), e);
            exitCode = 1;
        }
        int code = exitCode;
        System.exit(SpringApplication.exit(context, (ExitCodeGenerator) () -> code));
    }
}
