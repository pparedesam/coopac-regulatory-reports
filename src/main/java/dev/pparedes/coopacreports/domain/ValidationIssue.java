package dev.pparedes.coopacreports.domain;

/** A data-quality finding on a source record. */
public record ValidationIssue(IssueCode code, String entity, String reference, String message) {

    public IssueCode.Severity severity() {
        return code.severity();
    }

    public boolean blocking() {
        return code.severity() == IssueCode.Severity.ERROR;
    }
}
