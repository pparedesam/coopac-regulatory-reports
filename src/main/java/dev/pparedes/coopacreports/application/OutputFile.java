package dev.pparedes.coopacreports.application;

import java.nio.file.Path;

public record OutputFile(String name, String kind, Path path, long sizeBytes, String sha256) {
}
