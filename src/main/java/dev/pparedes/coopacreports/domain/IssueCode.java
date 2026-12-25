package dev.pparedes.coopacreports.domain;

/** Data-quality rules. ERROR excludes the record from the regulatory report; WARNING keeps it. */
public enum IssueCode {
    MISSING_DOCUMENT(Severity.ERROR),
    INVALID_DOCUMENT_FORMAT(Severity.ERROR),
    INVALID_CHECK_DIGIT(Severity.ERROR),
    UNKNOWN_DOCUMENT_TYPE(Severity.ERROR),
    UNKNOWN_CREDIT_TYPE(Severity.ERROR),
    NEGATIVE_BALANCE(Severity.ERROR),
    INCONSISTENT_DATES(Severity.ERROR),
    PREFERRED_COLLATERAL_WITHOUT_VALUE(Severity.WARNING);

    public enum Severity { ERROR, WARNING }

    private final Severity severity;

    IssueCode(Severity severity) {
        this.severity = severity;
    }

    public Severity severity() {
        return severity;
    }
}
