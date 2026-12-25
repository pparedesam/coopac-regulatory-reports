package dev.pparedes.coopacreports.infrastructure.config;

import dev.pparedes.coopacreports.application.CoreBankingSource;
import dev.pparedes.coopacreports.application.MonthlyRunService;
import dev.pparedes.coopacreports.application.PortfolioTransformer;
import dev.pparedes.coopacreports.application.ReportFileGenerator;
import dev.pparedes.coopacreports.application.ReportingMart;
import dev.pparedes.coopacreports.domain.ClassificationPolicy;
import dev.pparedes.coopacreports.domain.OverduePolicy;
import dev.pparedes.coopacreports.domain.ProvisionPolicy;
import dev.pparedes.coopacreports.infrastructure.cli.RunPeriodCommand;
import dev.pparedes.coopacreports.infrastructure.demo.DemoDataInitializer;
import dev.pparedes.coopacreports.infrastructure.demo.SyntheticPortfolioGenerator;
import dev.pparedes.coopacreports.infrastructure.files.DebtorReportWriter;
import dev.pparedes.coopacreports.infrastructure.files.ExcelSummaryWriter;
import dev.pparedes.coopacreports.infrastructure.files.ReportFileService;
import dev.pparedes.coopacreports.infrastructure.files.ValidationReportWriter;
import dev.pparedes.coopacreports.infrastructure.jdbc.JdbcCoreBankingSource;
import dev.pparedes.coopacreports.infrastructure.jdbc.JdbcReportingMart;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;

/** Wires the framework-free domain and application classes. Invalid rule tables fail at startup. */
@Configuration
public class ApplicationConfiguration {

    @Bean
    @ConditionalOnMissingBean
    Clock clock() {
        return Clock.systemDefaultZone();
    }

    @Bean
    PortfolioTransformer portfolioTransformer(CoopacProperties props) {
        CoopacProperties.Provisions p = props.provisions();
        return new PortfolioTransformer(
                new ClassificationPolicy(props.classification()),
                new ProvisionPolicy(p.generic(), p.withoutCollateral(), p.withPreferredCollateral()),
                new OverduePolicy(props.overdueAfterDays()));
    }

    @Bean
    CoreBankingSource coreBankingSource(NamedParameterJdbcTemplate jdbc) {
        return new JdbcCoreBankingSource(jdbc);
    }

    @Bean
    ReportingMart reportingMart(NamedParameterJdbcTemplate jdbc) {
        return new JdbcReportingMart(jdbc);
    }

    @Bean
    ReportFileGenerator reportFileGenerator(CoopacProperties props) {
        return new ReportFileService(new DebtorReportWriter(props), new ExcelSummaryWriter(),
                new ValidationReportWriter());
    }

    @Bean
    MonthlyRunService monthlyRunService(CoreBankingSource source, PortfolioTransformer transformer,
                                        ReportFileGenerator files, ReportingMart mart,
                                        PlatformTransactionManager txManager, CoopacProperties props, Clock clock) {
        return new MonthlyRunService(source, transformer, files, mart, new TransactionTemplate(txManager),
                props.outputDir(), clock);
    }

    @Bean
    SyntheticPortfolioGenerator syntheticPortfolioGenerator(JdbcTemplate jdbc) {
        return new SyntheticPortfolioGenerator(jdbc);
    }

    @Bean
    DemoDataInitializer demoDataInitializer(SyntheticPortfolioGenerator generator, CoopacProperties props) {
        return new DemoDataInitializer(generator, props.demo());
    }

    @Bean
    RunPeriodCommand runPeriodCommand(MonthlyRunService runService, ConfigurableApplicationContext context) {
        return new RunPeriodCommand(runService, context);
    }
}
