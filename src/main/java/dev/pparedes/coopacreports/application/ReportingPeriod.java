package dev.pparedes.coopacreports.application;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;

/** A monthly reporting period such as {@code 202406}; its cutoff is the last calendar day. */
public record ReportingPeriod(YearMonth month) {

    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("uuuuMM");

    public static ReportingPeriod parse(String value) {
        if (value == null || !value.matches("\\d{6}")) {
            throw new InvalidPeriodException("Period must have the form yyyyMM, got '" + value + "'");
        }
        try {
            YearMonth month = YearMonth.parse(value, FORMAT);
            if (month.getYear() < 2000) {
                throw new InvalidPeriodException("Period year must be 2000 or later, got " + value);
            }
            return new ReportingPeriod(month);
        } catch (DateTimeException e) {
            throw new InvalidPeriodException("Invalid period '" + value + "': month must be 01-12");
        }
    }

    public LocalDate cutoffDate() {
        return month.atEndOfMonth();
    }

    public String code() {
        return month.format(FORMAT);
    }

    @Override
    public String toString() {
        return code();
    }
}
