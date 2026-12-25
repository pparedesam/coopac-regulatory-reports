package dev.pparedes.coopacreports.infrastructure.files;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** One field of a fixed-width record. */
public record FieldSpec(@NotBlank String name, @Positive int length, @NotNull FieldType type) {

    public enum FieldType {
        /** Left-aligned, space-padded, upper-case ASCII; truncated when too long. */
        ALPHA,
        /** Right-aligned, zero-padded integer; overflow is an error. */
        NUMERIC,
        /** Amount with two implied decimals (12.34 -> 1234), zero-padded; overflow or negatives are errors. */
        AMOUNT,
        /** Date as yyyyMMdd. */
        DATE
    }
}
