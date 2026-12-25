# coopac-regulatory-reports

Monthly ETL and reporting engine for Peruvian savings and credit cooperatives (COOPAC): classifies the loan portfolio, computes provisions and produces the supervisor's credit debtors report, an Excel summary and a data-quality report.

[![CI](https://github.com/pparedesam/coopac-regulatory-reports/actions/workflows/ci.yml/badge.svg)](https://github.com/pparedesam/coopac-regulatory-reports/actions/workflows/ci.yml)
![Java](https://img.shields.io/badge/Java-17-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3-6DB33F)
![License](https://img.shields.io/badge/license-MIT-blue)

## Problem

Every month a cooperative has to classify each debtor by days in arrears, align them to their worst loan, book provisions and send fixed-width files to the banking supervisor. In many institutions this is still a chain of SQL exports, Excel formulas and copy-paste: a dragged formula, a sorted column or a debtor with a missing DNI silently changes provisions or gets the file rejected, and nobody can reproduce last month's numbers. This project turns that process into a repeatable, tested pipeline keyed by period.

## Key decisions

1. **Regulation is configuration, not code.** The classification rule table (days-past-due bounds per credit type and category), generic and specific provision rates, overdue thresholds and the whole fixed-width layout live in `application.yml` and are validated at startup (thresholds strictly increasing, rates in `[0, 1]`, collateralized rate never above uncollateralized). The defaults follow SBS-style rules; the file is an **SBS-style layout, configurable**, not a claim of the official specification.
2. **Money is `BigDecimal` with scale 2 and `HALF_EVEN`, never `double`.** Provisions split the balance into the part covered by preferred collateral and the rest, and round once at the end. Ratios (NPL, coverage) are scale 4. Excel cells are display-only; the exact values live in the mart.
3. **Idempotent runs keyed by period.** A run extracts the source *as of the cutoff date* (payments after it are ignored), writes files to a staging directory, then deletes and reloads the period in one transaction and swaps the directory. Rerunning `202406` replaces it, a failed rerun leaves the previous version intact, and any closed month can be rebuilt with the same result.
4. **Pure transform, thin adapters.** Extract is set-based plain JDBC; classification, alignment, provisions and indicators are framework-free classes fed with plain records, so the rules are tested table-driven without a database. A COOPAC portfolio fits comfortably in memory.
5. **Data quality is a first-class output.** Missing DNI/RUC, invalid RUC check digit (modulo 11), negative balances and inconsistent dates are `ERROR`s that exclude the record from the supervisor file; preferred collateral without appraisal is a `WARNING` (treated as uncovered). Everything lands in a CSV and an API endpoint instead of in someone's inbox.
6. **The fixed-width writer refuses to guess.** Every line is padded to the exact record length, text is normalized to upper-case ASCII (`PÉREZ` becomes `PEREZ`), numbers that do not fit or negative amounts throw instead of being truncated, and the trailer carries record count, debtor count and control totals.

## Architecture

```mermaid
flowchart LR
    subgraph core ["core schema (core banking)"]
        D[(debtor)] --- L[(loan)] --- I[(installment)]
        L --- P[(payment)]
        L --- C[(collateral)]
    end
    core -->|extract as of cutoff| T
    subgraph transform ["transform (pure Java)"]
        T[validate] --> DPD[days past due] --> CL[classify<br/>rule table] --> AL[align worst<br/>per debtor] --> PR[provisions] --> IN[NPL / coverage]
    end
    IN -->|one transaction per period| M[(mart schema)]
    IN --> F1[RCD fixed-width<br/>header/detail/trailer]
    IN --> F2[Excel summary]
    IN --> F3[validation CSV]
    API[REST /api/v1/periods] --> RUN[MonthlyRunService]
    CLI[CLI --run-period] --> RUN
    RUN --> core
    RUN --> M
```

## Run it

```bash
mvn -B verify                       # 74 tests: rule tables, provisions, file layout, end-to-end on H2
docker compose up --build           # PostgreSQL + app, seeded with 5,000 synthetic loans for 202406
```

Without Docker, the app runs on in-memory H2:

```bash
mvn spring-boot:run -Dspring-boot.run.arguments="--coopac.demo.generate-loans=2000"
```

```bash
curl -s -X POST localhost:8080/api/v1/periods/202406/run        # run or rerun the period
curl -s localhost:8080/api/v1/periods/202406                     # indicators + portfolio by classification
curl -s "localhost:8080/api/v1/periods/202406/validation-issues?severity=error"
curl -s localhost:8080/api/v1/periods/202406/files
curl -s -O localhost:8080/api/v1/periods/202406/files/RCD_00999_202406.txt
```

Batch mode for a scheduler (exit code `0` ok, `2` completed with data-quality errors, `1` failed):

```bash
java -jar target/coopac-regulatory-reports.jar --run-period=202406 --spring.main.web-application-type=none
```

Errors are `application/problem+json` (`400` bad or still-open period, `404` period not run, `409` run already in progress). OpenAPI UI: http://localhost:8080/swagger-ui.html

## Tech stack

Java 17 · Spring Boot 3.3 · Spring JDBC · Flyway · PostgreSQL / H2 · Apache POI · springdoc-openapi · JUnit 5 · MockMvc · Docker · GitHub Actions

## What I'd add next

- Reprogrammed/refinanced loan flags and the external alignment rule (worst classification reported by other institutions).
- Period-over-period reconciliation (balance roll-forward, migration matrix between categories) before the file is released.
- Signed delivery of the files to an SFTP drop with a checksum manifest.
