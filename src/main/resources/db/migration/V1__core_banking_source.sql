-- Source schema: a simplified core-banking model as the cooperative's operational system stores it.
-- The ETL only reads from here.
CREATE SCHEMA IF NOT EXISTS core;

CREATE TABLE core.debtor (
    debtor_id   BIGINT       PRIMARY KEY,
    doc_type    VARCHAR(2),
    doc_number  VARCHAR(20),
    full_name   VARCHAR(150) NOT NULL
);

CREATE TABLE core.loan (
    loan_id            BIGINT        PRIMARY KEY,
    loan_number        VARCHAR(20)   NOT NULL UNIQUE,
    debtor_id          BIGINT        NOT NULL REFERENCES core.debtor (debtor_id),
    product_code       VARCHAR(5)    NOT NULL,
    disbursement_date  DATE          NOT NULL,
    maturity_date      DATE          NOT NULL,
    disbursed_amount   NUMERIC(18,2) NOT NULL,
    currency           CHAR(3)       NOT NULL DEFAULT 'PEN'
);
CREATE INDEX ix_loan_debtor ON core.loan (debtor_id);

CREATE TABLE core.installment (
    loan_id         BIGINT        NOT NULL REFERENCES core.loan (loan_id),
    installment_no  INT           NOT NULL,
    due_date        DATE          NOT NULL,
    principal_due   NUMERIC(18,2) NOT NULL,
    interest_due    NUMERIC(18,2) NOT NULL,
    PRIMARY KEY (loan_id, installment_no)
);

CREATE TABLE core.payment (
    payment_id      BIGINT        PRIMARY KEY,
    loan_id         BIGINT        NOT NULL REFERENCES core.loan (loan_id),
    installment_no  INT           NOT NULL,
    payment_date    DATE          NOT NULL,
    principal_paid  NUMERIC(18,2) NOT NULL,
    interest_paid   NUMERIC(18,2) NOT NULL
);
CREATE INDEX ix_payment_loan_date ON core.payment (loan_id, payment_date);

CREATE TABLE core.collateral (
    collateral_id    BIGINT        PRIMARY KEY,
    loan_id          BIGINT        NOT NULL REFERENCES core.loan (loan_id),
    collateral_type  VARCHAR(30)   NOT NULL,
    preferred        BOOLEAN       NOT NULL,
    appraised_value  NUMERIC(18,2)
);
