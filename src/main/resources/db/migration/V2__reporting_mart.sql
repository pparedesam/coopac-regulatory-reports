-- Reporting mart: one immutable snapshot per period. A rerun deletes and reloads the period.
CREATE SCHEMA IF NOT EXISTS mart;

CREATE TABLE mart.report_run (
    period               VARCHAR(6)    PRIMARY KEY,
    cutoff_date          DATE          NOT NULL,
    status               VARCHAR(30)   NOT NULL,
    run_count            INT           NOT NULL,
    loan_count           INT           NOT NULL,
    debtor_count         INT           NOT NULL,
    excluded_loan_count  INT           NOT NULL,
    total_balance        NUMERIC(18,2) NOT NULL,
    overdue_balance      NUMERIC(18,2) NOT NULL,
    total_provision      NUMERIC(18,2) NOT NULL,
    npl_ratio            NUMERIC(9,4)  NOT NULL,
    coverage_ratio       NUMERIC(9,4),
    error_count          INT           NOT NULL,
    warning_count        INT           NOT NULL,
    executed_at          TIMESTAMP     NOT NULL
);

CREATE TABLE mart.loan_classification (
    period            VARCHAR(6)    NOT NULL,
    loan_id           BIGINT        NOT NULL,
    loan_number       VARCHAR(20)   NOT NULL,
    debtor_id         BIGINT        NOT NULL,
    doc_type          VARCHAR(2)    NOT NULL,
    doc_number        VARCHAR(20)   NOT NULL,
    debtor_name       VARCHAR(150)  NOT NULL,
    credit_type       VARCHAR(20)   NOT NULL,
    balance           NUMERIC(18,2) NOT NULL,
    days_past_due     INT           NOT NULL,
    own_category      VARCHAR(12)   NOT NULL,
    aligned_category  VARCHAR(12)   NOT NULL,
    covered_amount    NUMERIC(18,2) NOT NULL,
    provision_amount  NUMERIC(18,2) NOT NULL,
    overdue           BOOLEAN       NOT NULL,
    PRIMARY KEY (period, loan_id)
);

CREATE TABLE mart.validation_issue (
    period     VARCHAR(6)   NOT NULL,
    seq        INT          NOT NULL,
    severity   VARCHAR(10)  NOT NULL,
    code       VARCHAR(40)  NOT NULL,
    entity     VARCHAR(20)  NOT NULL,
    reference  VARCHAR(40)  NOT NULL,
    message    VARCHAR(255) NOT NULL,
    PRIMARY KEY (period, seq)
);

CREATE TABLE mart.report_file (
    period      VARCHAR(6)   NOT NULL,
    file_name   VARCHAR(80)  NOT NULL,
    kind        VARCHAR(30)  NOT NULL,
    size_bytes  BIGINT       NOT NULL,
    sha256      VARCHAR(64)  NOT NULL,
    PRIMARY KEY (period, file_name)
);
