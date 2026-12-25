package dev.pparedes.coopacreports.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentRulesTest {

    @ParameterizedTest(name = "type {0} number ''{1}'' -> {2}")
    @CsvSource(nullValues = "NULL", textBlock = """
            1, 45678912,    NULL
            1, 4567891,     INVALID_DOCUMENT_FORMAT
            1, 4567891A,    INVALID_DOCUMENT_FORMAT
            1, NULL,        MISSING_DOCUMENT
            6, 20100123453, NULL
            6, 20100123450, INVALID_CHECK_DIGIT
            6, 30100123453, INVALID_DOCUMENT_FORMAT
            6, 2010012345,  INVALID_DOCUMENT_FORMAT
            4, 001234567,   UNKNOWN_DOCUMENT_TYPE
            """)
    void checksPeruvianDocuments(String type, String number, IssueCode expected) {
        assertThat(DocumentRules.check(type, number)).isEqualTo(Optional.ofNullable(expected));
    }

    @Test
    void blankNumberIsMissing() {
        assertThat(DocumentRules.check("1", "   ")).contains(IssueCode.MISSING_DOCUMENT);
    }

    @Test
    void rucCheckDigitUsesModulo11() {
        assertThat(DocumentRules.rucCheckDigit("2010012345")).isEqualTo(3);
        assertThat(DocumentRules.isValidRucCheckDigit("20100123453")).isTrue();
    }
}
