package dev.pparedes.coopacreports.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReportingPeriodTest {

    @Test
    void cutoffIsLastDayOfMonth() {
        assertThat(ReportingPeriod.parse("202402").cutoffDate()).isEqualTo(LocalDate.of(2024, 2, 29));
        assertThat(ReportingPeriod.parse("202406").code()).isEqualTo("202406");
    }

    @ParameterizedTest
    @ValueSource(strings = {"202413", "202400", "2024-06", "20246", "abcdef", "199912"})
    void rejectsMalformedPeriods(String value) {
        assertThatThrownBy(() -> ReportingPeriod.parse(value)).isInstanceOf(InvalidPeriodException.class);
    }
}
