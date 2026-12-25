package dev.pparedes.coopacreports.api.dto;

public record FileResponse(String name, String kind, long sizeBytes, String sha256, String href) {
}
