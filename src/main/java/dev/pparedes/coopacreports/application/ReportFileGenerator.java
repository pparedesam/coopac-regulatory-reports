package dev.pparedes.coopacreports.application;

import java.nio.file.Path;
import java.util.List;

/** Writes the period's output files into a directory. */
public interface ReportFileGenerator {

    List<OutputFile> generate(PortfolioResult result, Path directory);
}
