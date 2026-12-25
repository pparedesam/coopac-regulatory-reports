package dev.pparedes.coopacreports.infrastructure.files;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * Formats a record from named values according to a field layout, padding the line with
 * spaces to the configured record length so every line has exactly the same width.
 */
public class FixedWidthRecordFormatter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.BASIC_ISO_DATE;

    private final int recordLength;

    public FixedWidthRecordFormatter(int recordLength) {
        this.recordLength = recordLength;
    }

    public void validate(String recordName, List<FieldSpec> fields) {
        int width = fields.stream().mapToInt(FieldSpec::length).sum();
        if (width > recordLength) {
            throw new IllegalArgumentException("%s layout is %d characters wide, record length is %d"
                    .formatted(recordName, width, recordLength));
        }
    }

    public String format(List<FieldSpec> fields, Map<String, ?> values) {
        StringBuilder line = new StringBuilder(recordLength);
        for (FieldSpec field : fields) {
            if (!values.containsKey(field.name())) {
                throw new IllegalArgumentException("No value supplied for field " + field.name());
            }
            line.append(formatField(field, values.get(field.name())));
        }
        while (line.length() < recordLength) {
            line.append(' ');
        }
        return line.toString();
    }

    static String formatField(FieldSpec field, Object value) {
        return switch (field.type()) {
            case ALPHA -> alpha(value == null ? "" : value.toString(), field.length());
            case NUMERIC -> numeric(field, value == null ? "0" : new BigDecimal(value.toString()).toBigIntegerExact().toString());
            case AMOUNT -> numeric(field, amount(field, (BigDecimal) value));
            case DATE -> {
                String date = value == null ? "" : ((LocalDate) value).format(DATE);
                yield alpha(date, field.length());
            }
        };
    }

    private static String alpha(String value, int length) {
        String ascii = Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replaceAll("[^\\x20-\\x7E]", " ")
                .toUpperCase();
        if (ascii.length() >= length) {
            return ascii.substring(0, length);
        }
        return ascii + " ".repeat(length - ascii.length());
    }

    private static String amount(FieldSpec field, BigDecimal value) {
        BigDecimal amount = value == null ? BigDecimal.ZERO : value;
        if (amount.signum() < 0) {
            throw new IllegalArgumentException("Negative amount in field " + field.name() + ": " + amount);
        }
        return amount.setScale(2, RoundingMode.HALF_EVEN).unscaledValue().toString();
    }

    private static String numeric(FieldSpec field, String digits) {
        if (digits.startsWith("-")) {
            throw new IllegalArgumentException("Negative value in numeric field " + field.name());
        }
        if (digits.length() > field.length()) {
            throw new IllegalArgumentException("Value %s overflows field %s (%d digits)"
                    .formatted(digits, field.name(), field.length()));
        }
        return "0".repeat(field.length() - digits.length()) + digits;
    }
}
