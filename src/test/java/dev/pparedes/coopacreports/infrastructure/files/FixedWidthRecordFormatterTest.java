package dev.pparedes.coopacreports.infrastructure.files;

import dev.pparedes.coopacreports.infrastructure.files.FieldSpec.FieldType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FixedWidthRecordFormatterTest {

    private final FixedWidthRecordFormatter formatter = new FixedWidthRecordFormatter(30);
    private final List<FieldSpec> layout = List.of(
            new FieldSpec("name", 8, FieldType.ALPHA),
            new FieldSpec("count", 4, FieldType.NUMERIC),
            new FieldSpec("amount", 8, FieldType.AMOUNT),
            new FieldSpec("date", 8, FieldType.DATE));

    @Test
    void padsAlignsAndFillsToRecordLength() {
        String line = formatter.format(layout, Map.of("name", "Núñez", "count", 7,
                "amount", new BigDecimal("1234.5"), "date", LocalDate.of(2024, 6, 30)));

        assertThat(line).isEqualTo("NUNEZ   00070012345020240630  ");
        assertThat(line).hasSize(30);
    }

    @Test
    void truncatesLongTextButRejectsNumericOverflow() {
        assertThat(FixedWidthRecordFormatter.formatField(new FieldSpec("n", 4, FieldType.ALPHA), "ABCDEFG"))
                .isEqualTo("ABCD");
        assertThatThrownBy(() -> FixedWidthRecordFormatter.formatField(new FieldSpec("c", 2, FieldType.NUMERIC), 123))
                .hasMessageContaining("overflows");
        assertThatThrownBy(() -> FixedWidthRecordFormatter.formatField(
                new FieldSpec("a", 10, FieldType.AMOUNT), new BigDecimal("-1.00")))
                .hasMessageContaining("Negative");
    }

    @Test
    void rejectsLayoutWiderThanRecordAndMissingValues() {
        assertThatThrownBy(() -> new FixedWidthRecordFormatter(10).validate("detail", layout))
                .hasMessageContaining("28 characters wide");
        assertThatThrownBy(() -> formatter.format(layout, Map.of("name", "X")))
                .hasMessageContaining("No value supplied");
    }
}
