package dev.pparedes.coopacreports.api;

import dev.pparedes.coopacreports.application.ReportingPeriod;
import dev.pparedes.coopacreports.infrastructure.demo.SyntheticPortfolioGenerator;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** End-to-end: H2 source with a hand-checked fixture, full run through the REST API, files on disk. */
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = {"/clean.sql", "/fixture-portfolio.sql"})
class PeriodRunIntegrationTest {

    private static final Path OUTPUT = createTempDir();

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("coopac.output-dir", OUTPUT::toString);
    }

    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock testClock() {
            return Clock.fixed(Instant.parse("2024-07-15T12:00:00Z"), ZoneId.of("America/Lima"));
        }
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    SyntheticPortfolioGenerator generator;

    @Test
    void runsThePeriodEndToEnd() throws Exception {
        mvc.perform(post("/api/v1/periods/202406/run"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.period").value("202406"))
                .andExpect(jsonPath("$.cutoffDate").value("2024-06-30"))
                .andExpect(jsonPath("$.status").value("COMPLETED_WITH_ERRORS"))
                .andExpect(jsonPath("$.runCount").value(1))
                .andExpect(jsonPath("$.loanCount").value(5))
                .andExpect(jsonPath("$.debtorCount").value(3))
                .andExpect(jsonPath("$.excludedLoanCount").value(4))
                .andExpect(jsonPath("$.totalBalance").value(170400.00))
                .andExpect(jsonPath("$.overdueBalance").value(40900.00))
                .andExpect(jsonPath("$.totalProvision").value(22426.00))
                .andExpect(jsonPath("$.nplRatio").value(0.2400))
                .andExpect(jsonPath("$.coverageRatio").value(0.5483))
                .andExpect(jsonPath("$.errorCount").value(4))
                .andExpect(jsonPath("$.warningCount").value(1))
                .andExpect(jsonPath("$.byCategory[0].category").value("NORMAL"))
                .andExpect(jsonPath("$.byCategory[0].balance").value(118000.00))
                .andExpect(jsonPath("$.byCategory[0].provision").value(826.00))
                .andExpect(jsonPath("$.byCategory[2].category").value("DEFICIENTE"))
                .andExpect(jsonPath("$.byCategory[2].loans").value(2))
                .andExpect(jsonPath("$.byCategory[2].debtors").value(1))
                .andExpect(jsonPath("$.byCategory[2].provision").value(600.00))
                .andExpect(jsonPath("$.byCategory[3].category").value("DUDOSO"))
                .andExpect(jsonPath("$.byCategory[3].balance").value(50000.00))
                .andExpect(jsonPath("$.byCategory[3].provision").value(21000.00))
                .andExpect(jsonPath("$.files", hasSize(3)));

        // Debtor alignment: the current microenterprise loan follows the debtor's worst classification.
        assertThat(jdbc.queryForMap("SELECT own_category, aligned_category, provision_amount FROM "
                + "mart.loan_classification WHERE period = '202406' AND loan_number = 'MIC-002'"))
                .containsEntry("own_category", "NORMAL")
                .containsEntry("aligned_category", "DEFICIENTE")
                .containsEntry("provision_amount", new BigDecimal("375.00"));

        mvc.perform(get("/api/v1/periods/202406/validation-issues"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[?(@.code == 'MISSING_DOCUMENT')].reference").value("D-3"))
                .andExpect(jsonPath("$[?(@.code == 'INVALID_CHECK_DIGIT')].reference").value("D-4"))
                .andExpect(jsonPath("$[?(@.code == 'INCONSISTENT_DATES')].reference").value("CON-007"))
                .andExpect(jsonPath("$[?(@.code == 'NEGATIVE_BALANCE')].reference").value("CON-008"))
                .andExpect(jsonPath("$[?(@.code == 'PREFERRED_COLLATERAL_WITHOUT_VALUE')].severity").value("WARNING"));
        mvc.perform(get("/api/v1/periods/202406/validation-issues").param("severity", "warning"))
                .andExpect(jsonPath("$", hasSize(1)));

        mvc.perform(get("/api/v1/periods/202406/files"))
                .andExpect(jsonPath("$[0].name").value("RCD_00999_202406.txt"))
                .andExpect(jsonPath("$[0].href").value("/api/v1/periods/202406/files/RCD_00999_202406.txt"));

        byte[] report = mvc.perform(get("/api/v1/periods/202406/files/RCD_00999_202406.txt"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("RCD_00999_202406.txt")))
                .andReturn().getResponse().getContentAsByteArray();
        List<String> lines = List.of(new String(report, StandardCharsets.US_ASCII).split("\r\n"));
        assertThat(lines).hasSize(7).allSatisfy(l -> assertThat(l).hasSize(200));
        assertThat(lines.subList(1, 6)).extracting(l -> l.substring(86, 93))
                .containsExactly("CON-001", "HIP-004", "MIC-002", "PEQ-003", "PEQ-011");
        assertThat(lines.get(6).substring(0, 73)).isEqualTo("9" + "000000005" + "000000003"
                + "000000000017040000" + "000000000003000000" + "000000000002242600");

        byte[] xlsx = mvc.perform(get("/api/v1/periods/202406/files/portfolio-summary-202406.xlsx"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .andReturn().getResponse().getContentAsByteArray();
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            Sheet sheet = workbook.getSheet("By classification");
            assertThat(sheet.getRow(4).getCell(0).getStringCellValue()).isEqualTo("Dudoso");
            assertThat(sheet.getRow(4).getCell(2).getNumericCellValue()).isEqualTo(2);
            assertThat(sheet.getRow(4).getCell(4).getNumericCellValue()).isEqualTo(50000.00);
            assertThat(sheet.getRow(6).getCell(5).getNumericCellValue()).isEqualTo(22426.00);
            assertThat(workbook.getSheet("Indicators")).isNotNull();
        }

        mvc.perform(get("/api/v1/periods/202406/files/validation-report-202406.csv"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("ERROR,NEGATIVE_BALANCE,LOAN,CON-008,")));
    }

    @Test
    void rerunReplacesThePeriodInsteadOfDuplicatingIt() throws Exception {
        mvc.perform(post("/api/v1/periods/202406/run")).andExpect(status().isOk());
        mvc.perform(post("/api/v1/periods/202406/run"))
                .andExpect(jsonPath("$.runCount").value(2))
                .andExpect(jsonPath("$.loanCount").value(5))
                .andExpect(jsonPath("$.totalBalance").value(170400.00));
        assertThat(count("mart.loan_classification")).isEqualTo(5);
        assertThat(count("mart.validation_issue")).isEqualTo(5);
        assertThat(count("mart.report_file")).isEqualTo(3);

        // A late-posted payment changes the source; the rerun must reflect it and replace the old snapshot.
        jdbc.update("INSERT INTO core.payment VALUES (100, 1, 4, DATE '2024-06-20', 100.00, 14.00)");
        mvc.perform(post("/api/v1/periods/202406/run"))
                .andExpect(jsonPath("$.runCount").value(3))
                .andExpect(jsonPath("$.totalBalance").value(170300.00));
        assertThat(jdbc.queryForMap("SELECT days_past_due, aligned_category, balance FROM mart.loan_classification "
                + "WHERE period = '202406' AND loan_number = 'CON-001'"))
                .containsEntry("days_past_due", 15)
                .containsEntry("aligned_category", "CPP")
                .containsEntry("balance", new BigDecimal("800.00"));
        assertThat(count("mart.loan_classification")).isEqualTo(5);
        List<String> lines = Files.readAllLines(OUTPUT.resolve("202406").resolve("RCD_00999_202406.txt"));
        assertThat(lines.get(lines.size() - 1).substring(19, 37)).isEqualTo("000000000017030000");
        try (var staging = Files.list(OUTPUT)) {
            assertThat(staging.map(p -> p.getFileName().toString())).noneMatch(n -> n.startsWith(".staging"));
        }
    }

    @Test
    void periodsAreIndependentAndRebuiltAsOfTheirCutoff() throws Exception {
        mvc.perform(post("/api/v1/periods/202406/run")).andExpect(status().isOk());
        // May: CON-001 is 16 days late (CPP), PEQ-011 and HIP-004's third installment do not exist yet.
        mvc.perform(post("/api/v1/periods/202405/run"))
                .andExpect(jsonPath("$.cutoffDate").value("2024-05-31"))
                .andExpect(jsonPath("$.runCount").value(1));
        assertThat(jdbc.queryForObject("SELECT aligned_category FROM mart.loan_classification "
                + "WHERE period = '202405' AND loan_number = 'CON-001'", String.class)).isEqualTo("CPP");
        mvc.perform(get("/api/v1/periods/202406")).andExpect(jsonPath("$.loanCount").value(5));
    }

    @Test
    void rejectsInvalidOpenAndUnknownPeriods() throws Exception {
        mvc.perform(post("/api/v1/periods/202413/run"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.title").value("Invalid period"));
        mvc.perform(post("/api/v1/periods/202407/run"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("not closed")));
        mvc.perform(get("/api/v1/periods/202301"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/periods/202406/run")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/periods/202406/files/../../secret.txt"))
                .andExpect(status().is4xxClientError());
        mvc.perform(get("/api/v1/periods/202406/files/other.txt"))
                .andExpect(status().isNotFound());
    }

    @Test
    void runsOnASyntheticPortfolio() throws Exception {
        jdbc.execute("DELETE FROM core.payment; DELETE FROM core.installment; DELETE FROM core.collateral; "
                + "DELETE FROM core.loan; DELETE FROM core.debtor");
        SyntheticPortfolioGenerator.Result seeded = generator.generate(600, ReportingPeriod.parse("202406"), 7L);
        assertThat(seeded.loans()).isEqualTo(600);

        mvc.perform(post("/api/v1/periods/202406/run")).andExpect(status().isOk());

        Integer loans = jdbc.queryForObject("SELECT loan_count FROM mart.report_run WHERE period = '202406'",
                Integer.class);
        Integer excluded = jdbc.queryForObject(
                "SELECT excluded_loan_count FROM mart.report_run WHERE period = '202406'", Integer.class);
        assertThat(loans).isBetween(450, 600);
        assertThat(excluded).isPositive();
        assertThat(jdbc.queryForList("SELECT DISTINCT aligned_category FROM mart.loan_classification",
                String.class)).contains("NORMAL", "CPP", "DUDOSO", "PERDIDA");
        List<String> lines = Files.readAllLines(OUTPUT.resolve("202406").resolve("RCD_00999_202406.txt"));
        assertThat(lines).hasSize(loans + 2).allSatisfy(l -> assertThat(l).hasSize(200));
        assertThat(Integer.parseInt(lines.get(lines.size() - 1).substring(1, 10))).isEqualTo(loans);
    }

    private int count(String table) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE period = '202406'", Integer.class);
    }

    private static Path createTempDir() {
        try {
            return Files.createTempDirectory("coopac-out-");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
