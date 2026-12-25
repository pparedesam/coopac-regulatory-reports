package dev.pparedes.coopacreports.infrastructure.files;

import dev.pparedes.coopacreports.application.PortfolioResult;
import dev.pparedes.coopacreports.domain.ClassifiedLoan;
import dev.pparedes.coopacreports.domain.CreditType;
import dev.pparedes.coopacreports.domain.Money;
import dev.pparedes.coopacreports.domain.PortfolioIndicators;
import dev.pparedes.coopacreports.domain.RiskCategory;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;

/** Excel workbook with the portfolio by classification, by credit type and the key indicators. */
public class ExcelSummaryWriter {

    public String fileName(String period) {
        return "portfolio-summary-%s.xlsx".formatted(period);
    }

    public Path write(PortfolioResult result, Path directory) throws IOException {
        Path file = directory.resolve(fileName(result.period().code()));
        try (XSSFWorkbook workbook = new XSSFWorkbook(); OutputStream out = Files.newOutputStream(file)) {
            Styles styles = new Styles(workbook);
            writeByClassification(workbook.createSheet("By classification"), result, styles);
            writeByCreditType(workbook.createSheet("By credit type"), result, styles);
            writeIndicators(workbook.createSheet("Indicators"), result, styles);
            workbook.write(out);
        }
        return file;
    }

    private void writeByClassification(Sheet sheet, PortfolioResult result, Styles styles) {
        PortfolioIndicators ind = result.indicators();
        header(sheet.createRow(0), styles, "Category", "Code", "Loans", "Debtors", "Balance (PEN)",
                "Provision (PEN)", "% of portfolio");
        int r = 1;
        for (PortfolioIndicators.CategoryBreakdown b : ind.byCategory()) {
            Row row = sheet.createRow(r++);
            row.createCell(0).setCellValue(b.category().label());
            row.createCell(1).setCellValue(b.category().code());
            row.createCell(2).setCellValue(b.loans());
            row.createCell(3).setCellValue(b.debtors());
            money(row, 4, b.balance(), styles);
            money(row, 5, b.provision(), styles);
            percent(row, 6, Money.ratio(b.balance(), ind.totalBalance()), styles);
        }
        Row total = sheet.createRow(r);
        total.createCell(0).setCellValue("Total");
        total.createCell(2).setCellValue(ind.loanCount());
        total.createCell(3).setCellValue(ind.debtorCount());
        money(total, 4, ind.totalBalance(), styles);
        money(total, 5, ind.totalProvision(), styles);
        autosize(sheet, 7);
    }

    private void writeByCreditType(Sheet sheet, PortfolioResult result, Styles styles) {
        Map<CreditType, Map<RiskCategory, BigDecimal>> matrix = new EnumMap<>(CreditType.class);
        for (ClassifiedLoan loan : result.loans()) {
            matrix.computeIfAbsent(loan.creditType(), t -> new EnumMap<>(RiskCategory.class))
                    .merge(loan.alignedCategory(), loan.balance(), BigDecimal::add);
        }
        Row head = sheet.createRow(0);
        header(head, styles, "Credit type");
        int c = 1;
        for (RiskCategory category : RiskCategory.values()) {
            headerCell(head, c++, category.label(), styles);
        }
        headerCell(head, c, "Total", styles);
        int r = 1;
        for (CreditType type : CreditType.values()) {
            Row row = sheet.createRow(r++);
            row.createCell(0).setCellValue(type.name());
            Map<RiskCategory, BigDecimal> byCategory = matrix.getOrDefault(type, Map.of());
            BigDecimal rowTotal = Money.ZERO;
            int col = 1;
            for (RiskCategory category : RiskCategory.values()) {
                BigDecimal value = byCategory.getOrDefault(category, Money.ZERO);
                rowTotal = rowTotal.add(value);
                money(row, col++, value, styles);
            }
            money(row, col, rowTotal, styles);
        }
        autosize(sheet, RiskCategory.values().length + 2);
    }

    private void writeIndicators(Sheet sheet, PortfolioResult result, Styles styles) {
        PortfolioIndicators ind = result.indicators();
        header(sheet.createRow(0), styles, "Indicator", "Value");
        int r = 1;
        r = text(sheet, r, "Period", result.period().code());
        r = text(sheet, r, "Cutoff date", result.period().cutoffDate().toString());
        Row row = sheet.createRow(r++);
        row.createCell(0).setCellValue("Total balance (PEN)");
        money(row, 1, ind.totalBalance(), styles);
        row = sheet.createRow(r++);
        row.createCell(0).setCellValue("Overdue balance (PEN)");
        money(row, 1, ind.overdueBalance(), styles);
        row = sheet.createRow(r++);
        row.createCell(0).setCellValue("Total provisions (PEN)");
        money(row, 1, ind.totalProvision(), styles);
        row = sheet.createRow(r++);
        row.createCell(0).setCellValue("NPL ratio (morosidad)");
        percent(row, 1, ind.nplRatio(), styles);
        row = sheet.createRow(r++);
        row.createCell(0).setCellValue("Coverage ratio (provisions / overdue)");
        percent(row, 1, ind.coverageRatio(), styles);
        r = text(sheet, r, "Loans excluded by data-quality errors", String.valueOf(result.excludedLoans()));
        text(sheet, r, "Validation issues", String.valueOf(result.issues().size()));
        autosize(sheet, 2);
    }

    private static int text(Sheet sheet, int r, String label, String value) {
        Row row = sheet.createRow(r);
        row.createCell(0).setCellValue(label);
        row.createCell(1).setCellValue(value);
        return r + 1;
    }

    private static void header(Row row, Styles styles, String... titles) {
        for (int i = 0; i < titles.length; i++) {
            headerCell(row, i, titles[i], styles);
        }
    }

    private static void headerCell(Row row, int col, String title, Styles styles) {
        Cell cell = row.createCell(col);
        cell.setCellValue(title);
        cell.setCellStyle(styles.header);
    }

    private static void money(Row row, int col, BigDecimal value, Styles styles) {
        Cell cell = row.createCell(col);
        cell.setCellValue(value.doubleValue()); // display only; the exact values live in the mart
        cell.setCellStyle(styles.money);
    }

    private static void percent(Row row, int col, BigDecimal value, Styles styles) {
        Cell cell = row.createCell(col);
        if (value == null) {
            cell.setCellValue("n/a");
            return;
        }
        cell.setCellValue(value.doubleValue());
        cell.setCellStyle(styles.percent);
    }

    private static void autosize(Sheet sheet, int columns) {
        for (int i = 0; i < columns; i++) {
            sheet.setColumnWidth(i, i == 0 ? 40 * 256 : 18 * 256);
        }
    }

    private static final class Styles {
        final CellStyle header;
        final CellStyle money;
        final CellStyle percent;

        Styles(XSSFWorkbook workbook) {
            Font bold = workbook.createFont();
            bold.setBold(true);
            header = workbook.createCellStyle();
            header.setFont(bold);
            money = workbook.createCellStyle();
            money.setDataFormat(workbook.createDataFormat().getFormat("#,##0.00"));
            percent = workbook.createCellStyle();
            percent.setDataFormat(workbook.createDataFormat().getFormat("0.00%"));
        }
    }
}
