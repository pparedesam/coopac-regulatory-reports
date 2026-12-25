package dev.pparedes.coopacreports.domain;

import java.util.Optional;

/** Peruvian identity document checks (SUNAT catalog 06 codes: 1 = DNI, 6 = RUC). */
public final class DocumentRules {

    public static final String DNI = "1";
    public static final String RUC = "6";
    private static final int[] RUC_WEIGHTS = {5, 4, 3, 2, 7, 6, 5, 4, 3, 2};

    private DocumentRules() {
    }

    /** Returns the issue found, or empty when the document is valid. */
    public static Optional<IssueCode> check(String docType, String docNumber) {
        if (docNumber == null || docNumber.isBlank()) {
            return Optional.of(IssueCode.MISSING_DOCUMENT);
        }
        String number = docNumber.trim();
        String type = docType == null ? "" : docType.trim();
        return switch (type) {
            case DNI -> number.matches("\\d{8}") ? Optional.empty() : Optional.of(IssueCode.INVALID_DOCUMENT_FORMAT);
            case RUC -> {
                if (!number.matches("(10|15|17|20)\\d{9}")) {
                    yield Optional.of(IssueCode.INVALID_DOCUMENT_FORMAT);
                }
                yield isValidRucCheckDigit(number) ? Optional.empty() : Optional.of(IssueCode.INVALID_CHECK_DIGIT);
            }
            default -> Optional.of(IssueCode.UNKNOWN_DOCUMENT_TYPE);
        };
    }

    public static boolean isValidRucCheckDigit(String ruc) {
        return ruc.length() == 11 && ruc.chars().allMatch(Character::isDigit)
                && rucCheckDigit(ruc.substring(0, 10)) == ruc.charAt(10) - '0';
    }

    /** Modulo-11 check digit for the first 10 digits of a RUC. */
    public static int rucCheckDigit(String firstTenDigits) {
        int sum = 0;
        for (int i = 0; i < 10; i++) {
            sum += (firstTenDigits.charAt(i) - '0') * RUC_WEIGHTS[i];
        }
        int digit = 11 - (sum % 11);
        return digit == 10 ? 0 : digit == 11 ? 1 : digit;
    }
}
