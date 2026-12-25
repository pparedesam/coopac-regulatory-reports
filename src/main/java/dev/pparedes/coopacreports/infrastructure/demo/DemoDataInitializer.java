package dev.pparedes.coopacreports.infrastructure.demo;

import dev.pparedes.coopacreports.application.ReportingPeriod;
import dev.pparedes.coopacreports.infrastructure.config.CoopacProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;

/** Seeds the source schema with synthetic data when configured and the source is empty. */
@Order(Ordered.HIGHEST_PRECEDENCE)
public class DemoDataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataInitializer.class);

    private final SyntheticPortfolioGenerator generator;
    private final CoopacProperties.Demo demo;

    public DemoDataInitializer(SyntheticPortfolioGenerator generator, CoopacProperties.Demo demo) {
        this.generator = generator;
        this.demo = demo;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (demo.generateLoans() <= 0 || !generator.sourceIsEmpty()) {
            return;
        }
        SyntheticPortfolioGenerator.Result result = generator.generate(demo.generateLoans(),
                ReportingPeriod.parse(demo.asOfPeriod()), demo.seed());
        log.info("Synthetic core-banking data loaded: {}", result);
    }
}
