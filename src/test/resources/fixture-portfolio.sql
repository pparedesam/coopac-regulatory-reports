-- Hand-checked portfolio for period 202406 (cutoff 2024-06-30). Expected values are in PeriodRunIntegrationTest.
INSERT INTO core.debtor (debtor_id, doc_type, doc_number, full_name) VALUES
 (1, '1', '45678912',    'PÉREZ QUISPE JOSÉ'),
 (2, '6', '20100123453', 'COMERCIAL ANDINA S.A.C.'),
 (3, '1', '   ',         'SIN DOCUMENTO ROSA'),
 (4, '6', '20100123450', 'RUC CON DIGITO ERRADO SRL'),
 (5, '1', '12345678',    'ROJAS MENDOZA ANA');

INSERT INTO core.loan (loan_id, loan_number, debtor_id, product_code, disbursement_date, maturity_date, disbursed_amount) VALUES
 (1,  'CON-001', 1, 'CON', DATE '2024-01-15', DATE '2025-01-15', 1200.00),  -- 46 dpd -> DEFICIENTE
 (2,  'MIC-002', 1, 'MIC', DATE '2024-03-01', DATE '2024-09-01', 3000.00),  -- current, aligned to DEFICIENTE
 (3,  'PEQ-003', 2, 'PEQ', DATE '2023-12-10', DATE '2024-10-10', 50000.00), -- 112 dpd -> DUDOSO, 30k preferred collateral
 (4,  'HIP-004', 5, 'HIP', DATE '2024-03-31', DATE '2039-03-31', 120000.00),-- installment due on cutoff -> 0 dpd
 (5,  'CON-005', 3, 'CON', DATE '2024-02-01', DATE '2025-02-01', 1000.00),  -- debtor without document
 (6,  'MIC-006', 4, 'MIC', DATE '2024-02-01', DATE '2025-02-01', 2000.00),  -- debtor with invalid RUC
 (7,  'CON-007', 5, 'CON', DATE '2024-02-01', DATE '2024-01-01', 800.00),   -- maturity before disbursement
 (8,  'CON-008', 2, 'CON', DATE '2024-02-01', DATE '2025-02-01', 1000.00),  -- overpaid -> negative balance
 (9,  'CON-009', 1, 'CON', DATE '2024-01-10', DATE '2024-04-10', 500.00),   -- fully repaid
 (10, 'MIC-010', 5, 'MIC', DATE '2024-07-05', DATE '2025-07-05', 4000.00),  -- disbursed after cutoff
 (11, 'PEQ-011', 2, 'PEQ', DATE '2024-05-20', DATE '2025-05-20', 10000.00); -- 10 dpd, collateral without value

INSERT INTO core.installment (loan_id, installment_no, due_date, principal_due, interest_due) VALUES
 (1, 1, DATE '2024-02-15', 100.00, 20.00), (1, 2, DATE '2024-03-15', 100.00, 18.00),
 (1, 3, DATE '2024-04-15', 100.00, 16.00), (1, 4, DATE '2024-05-15', 100.00, 14.00),
 (1, 5, DATE '2024-06-15', 100.00, 12.00),
 (2, 1, DATE '2024-04-01', 500.00, 60.00), (2, 2, DATE '2024-05-01', 500.00, 50.00),
 (2, 3, DATE '2024-06-01', 500.00, 40.00), (2, 4, DATE '2024-07-01', 500.00, 30.00),
 (3, 1, DATE '2024-01-10', 5000.00, 900.00), (3, 2, DATE '2024-02-10', 5000.00, 800.00),
 (3, 3, DATE '2024-03-10', 5000.00, 700.00), (3, 4, DATE '2024-04-10', 5000.00, 600.00),
 (3, 5, DATE '2024-05-10', 5000.00, 500.00), (3, 6, DATE '2024-06-10', 5000.00, 400.00),
 (4, 1, DATE '2024-04-30', 1000.00, 900.00), (4, 2, DATE '2024-05-31', 1000.00, 890.00),
 (4, 3, DATE '2024-06-30', 1000.00, 880.00),
 (5, 1, DATE '2024-03-01', 100.00, 10.00),
 (6, 1, DATE '2024-03-01', 200.00, 20.00),
 (8, 1, DATE '2024-03-01', 1000.00, 20.00),
 (9, 1, DATE '2024-02-10', 250.00, 5.00), (9, 2, DATE '2024-03-10', 250.00, 3.00),
 (11, 1, DATE '2024-06-20', 1000.00, 150.00);

INSERT INTO core.payment (payment_id, loan_id, installment_no, payment_date, principal_paid, interest_paid) VALUES
 (1, 1, 1, DATE '2024-02-15', 100.00, 20.00), (2, 1, 2, DATE '2024-03-16', 100.00, 18.00),
 (3, 1, 3, DATE '2024-04-15', 100.00, 16.00),
 (4, 2, 1, DATE '2024-04-01', 500.00, 60.00), (5, 2, 2, DATE '2024-05-02', 500.00, 50.00),
 (6, 2, 3, DATE '2024-06-01', 500.00, 40.00),
 (7, 3, 1, DATE '2024-01-10', 5000.00, 900.00), (8, 3, 2, DATE '2024-02-12', 5000.00, 800.00),
 (9, 4, 1, DATE '2024-04-30', 1000.00, 900.00), (10, 4, 2, DATE '2024-05-31', 1000.00, 890.00),
 (11, 8, 1, DATE '2024-03-01', 1100.00, 20.00),
 (12, 9, 1, DATE '2024-02-10', 250.00, 5.00), (13, 9, 2, DATE '2024-03-10', 250.00, 3.00),
 (14, 2, 4, DATE '2024-07-01', 500.00, 30.00); -- after cutoff: ignored for 202406

INSERT INTO core.collateral (collateral_id, loan_id, collateral_type, preferred, appraised_value) VALUES
 (1, 3, 'DEPOSITO_GARANTIA', TRUE, 30000.00),
 (2, 4, 'HIPOTECA', TRUE, 200000.00),
 (3, 1, 'AVAL', FALSE, NULL),
 (4, 11, 'DEPOSITO_GARANTIA', TRUE, NULL);
