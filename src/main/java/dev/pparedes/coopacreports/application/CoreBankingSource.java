package dev.pparedes.coopacreports.application;

import java.time.LocalDate;

/** Extract port: reads the core-banking source as it stood at the cutoff date. */
public interface CoreBankingSource {

    SourceSnapshot extract(LocalDate cutoff);
}
