package dev.pparedes.coopacreports.api.dto;

import dev.pparedes.coopacreports.domain.ValidationIssue;

public record ValidationIssueResponse(String severity, String code, String entity, String reference, String message) {

    public static ValidationIssueResponse from(ValidationIssue issue) {
        return new ValidationIssueResponse(issue.severity().name(), issue.code().name(), issue.entity(),
                issue.reference(), issue.message());
    }
}
