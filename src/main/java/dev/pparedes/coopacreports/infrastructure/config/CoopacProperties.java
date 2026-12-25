package dev.pparedes.coopacreports.infrastructure.config;

import dev.pparedes.coopacreports.domain.ClassificationThresholds;
import dev.pparedes.coopacreports.domain.CreditType;
import dev.pparedes.coopacreports.domain.RiskCategory;
import dev.pparedes.coopacreports.infrastructure.files.FieldSpec;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

@Validated
@ConfigurationProperties(prefix = "coopac")
public record CoopacProperties(
        @NotBlank @Pattern(regexp = "\\d{1,5}") String entityCode,
        @NotBlank String reportCode,
        @NotNull Path outputDir,
        @Valid @NotNull Demo demo,
        @NotEmpty Map<CreditType, ClassificationThresholds> classification,
        @Valid @NotNull Provisions provisions,
        @NotEmpty Map<CreditType, Integer> overdueAfterDays,
        @Valid @NotNull Layout layout) {

    public record Demo(@DefaultValue("0") int generateLoans,
                       @DefaultValue("202406") String asOfPeriod,
                       @DefaultValue("42") long seed) {
    }

    public record Provisions(@NotEmpty Map<CreditType, BigDecimal> generic,
                             @NotEmpty Map<RiskCategory, BigDecimal> withoutCollateral,
                             @NotEmpty Map<RiskCategory, BigDecimal> withPreferredCollateral) {
    }

    public record Layout(@Positive int recordLength,
                         @DefaultValue("CRLF") LineSeparator lineSeparator,
                         @NotEmpty Map<CreditType, String> creditTypeCodes,
                         @NotEmpty List<FieldSpec> header,
                         @NotEmpty List<FieldSpec> detail,
                         @NotEmpty List<FieldSpec> trailer) {
    }

    public enum LineSeparator {
        CRLF("\r\n"), LF("\n");

        private final String value;

        LineSeparator(String value) {
            this.value = value;
        }

        public String value() {
            return value;
        }
    }
}
