package dev.pparedes.coopacreports.domain;

import java.util.Arrays;
import java.util.Optional;

/**
 * Retail credit types handled by a cooperative. Each maps from the product code
 * used by the core-banking system.
 */
public enum CreditType {
    SMALL_BUSINESS("PEQ"),
    MICROENTERPRISE("MIC"),
    CONSUMER("CON"),
    MORTGAGE("HIP");

    private final String sourceCode;

    CreditType(String sourceCode) {
        this.sourceCode = sourceCode;
    }

    public String sourceCode() {
        return sourceCode;
    }

    public static Optional<CreditType> fromSourceCode(String code) {
        if (code == null) {
            return Optional.empty();
        }
        String normalized = code.trim().toUpperCase();
        return Arrays.stream(values()).filter(t -> t.sourceCode.equals(normalized)).findFirst();
    }
}
