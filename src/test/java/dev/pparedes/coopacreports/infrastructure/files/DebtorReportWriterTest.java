package dev.pparedes.coopacreports.infrastructure.files;

import dev.pparedes.coopacreports.application.PortfolioResult;
import dev.pparedes.coopacreports.application.ReportingPeriod;
import dev.pparedes.coopacreports.domain.ClassifiedLoan;
import dev.pparedes.coopacreports.domain.CreditType;
import dev.pparedes.coopacreports.domain.PortfolioIndicators;
import dev.pparedes.coopacreports.domain.RiskCategory;
import dev.pparedes.coopacreports.infrastructure.config.CoopacProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DebtorReportWriterTest {

    @TempDir
    Path dir;

    private final CoopacProperties properties = ConfiguredProperties.load();

    @Test
    void writesHeaderDetailsAndTrailerWithExactWidthAndControlTotals() throws IOException {
        List<ClassifiedLoan> loans = List.of(
                loan(1, "CON-001", 10, "1", "45678912", "PÉREZ QUISPE JOSÉ", CreditType.CONSUMER, "900.00", 46,
                        RiskCategory.DEFICIENTE, "0.00", "225.00"),
                loan(2, "PEQ-003", 20, "6", "20100123453", "COMERCIAL ANDINA S.A.C.", CreditType.SMALL_BUSINESS,
                        "40000.00", 112, RiskCategory.DUDOSO, "30000.00", "15000.00"),
                loan(3, "PEQ-011", 20, "6", "20100123453", "COMERCIAL ANDINA S.A.C.", CreditType.SMALL_BUSINESS,
                        "10000.50", 10, RiskCategory.DUDOSO, "0.00", "6000.30"));
        PortfolioResult result = new PortfolioResult(ReportingPeriod.parse("202406"), loans, List.of(), 0,
                PortfolioIndicators.of(loans));

        Path file = new DebtorReportWriter(properties).write(result, dir);

        assertThat(file.getFileName()).hasToString("RCD_00999_202406.txt");
        String content = Files.readString(file, StandardCharsets.US_ASCII);
        assertThat(content).endsWith("\r\n");
        List<String> lines = List.of(content.split("\r\n"));
        assertThat(lines).hasSize(5).allSatisfy(line -> assertThat(line).hasSize(200));

        assertThat(lines.get(0)).startsWith("000999RCD120240620240630PEN");

        String first = lines.get(1);
        assertThat(first.substring(0, 1)).isEqualTo("1");
        assertThat(first.substring(1, 10)).isEqualTo("000000001");
        assertThat(first.substring(10, 11)).isEqualTo("1");
        assertThat(first.substring(11, 26)).isEqualTo("45678912       ");
        assertThat(first.substring(26, 86)).startsWith("PEREZ QUISPE JOSE ").hasSize(60);
        assertThat(first.substring(86, 106)).isEqualTo("CON-001             ");
        assertThat(first.substring(106, 108)).isEqualTo("12");
        assertThat(first.substring(108, 113)).isEqualTo("00046");
        assertThat(first.substring(113, 115)).isEqualTo("22");
        assertThat(first.substring(115, 130)).isEqualTo("000000000090000");
        assertThat(first.substring(145, 160)).isEqualTo("000000000022500");
        assertThat(first.substring(160)).isBlank();

        String trailer = lines.get(4);
        assertThat(trailer.substring(0, 1)).isEqualTo("9");
        assertThat(trailer.substring(1, 10)).isEqualTo("000000003");          // detail count
        assertThat(trailer.substring(10, 19)).isEqualTo("000000002");         // distinct debtors
        assertThat(trailer.substring(19, 37)).isEqualTo("000000000005090050"); // 50900.50
        assertThat(trailer.substring(37, 55)).isEqualTo("000000000003000000"); // 30000.00 covered
        assertThat(trailer.substring(55, 73)).isEqualTo("000000000002122530"); // 21225.30 provisions

        long detailBalanceCents = lines.subList(1, 4).stream()
                .mapToLong(l -> Long.parseLong(l.substring(115, 130))).sum();
        assertThat(detailBalanceCents).isEqualTo(Long.parseLong(trailer.substring(19, 37)));
    }

    @Test
    void emptyPortfolioStillHasHeaderAndZeroTrailer() throws IOException {
        PortfolioResult result = new PortfolioResult(ReportingPeriod.parse("202401"), List.of(), List.of(), 0,
                PortfolioIndicators.of(List.of()));

        List<String> lines = Files.readAllLines(new DebtorReportWriter(properties).write(result, dir));

        assertThat(lines).hasSize(2).allSatisfy(l -> assertThat(l).hasSize(200));
        assertThat(lines.get(1)).startsWith("9000000000000000000" + "0".repeat(54));
    }

    private static ClassifiedLoan loan(long id, String number, long debtor, String docType, String doc, String name,
                                       CreditType type, String balance, int dpd, RiskCategory category,
                                       String covered, String provision) {
        RiskCategory own = dpd > 60 ? RiskCategory.DUDOSO : dpd > 30 ? RiskCategory.DEFICIENTE : RiskCategory.CPP;
        return new ClassifiedLoan(id, number, debtor, docType, doc, name, type, new BigDecimal(balance), dpd, own,
                category, new BigDecimal(covered), new BigDecimal(provision), dpd > 15);
    }
}
