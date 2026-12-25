package dev.pparedes.coopacreports.infrastructure.jdbc;

import dev.pparedes.coopacreports.application.CoreBankingSource;
import dev.pparedes.coopacreports.application.SourceSnapshot;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.time.LocalDate;

/**
 * Set-based extract from the core-banking schema. Only rows that existed at the cutoff
 * are read, so any closed period can be rebuilt later with the same result.
 */
public class JdbcCoreBankingSource implements CoreBankingSource {

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcCoreBankingSource(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public SourceSnapshot extract(LocalDate cutoff) {
        MapSqlParameterSource params = new MapSqlParameterSource("cutoff", cutoff);
        var debtors = jdbc.query("""
                SELECT DISTINCT d.debtor_id, d.doc_type, d.doc_number, d.full_name
                  FROM core.debtor d JOIN core.loan l ON l.debtor_id = d.debtor_id
                 WHERE l.disbursement_date <= :cutoff
                """, params, (rs, i) -> new SourceSnapshot.Debtor(rs.getLong("debtor_id"),
                rs.getString("doc_type"), rs.getString("doc_number"), rs.getString("full_name")));
        var loans = jdbc.query("""
                SELECT loan_id, loan_number, debtor_id, product_code, disbursement_date, maturity_date, disbursed_amount
                  FROM core.loan WHERE disbursement_date <= :cutoff
                """, params, (rs, i) -> new SourceSnapshot.Loan(rs.getLong("loan_id"), rs.getString("loan_number"),
                rs.getLong("debtor_id"), rs.getString("product_code"),
                rs.getObject("disbursement_date", LocalDate.class), rs.getObject("maturity_date", LocalDate.class),
                rs.getBigDecimal("disbursed_amount")));
        var installments = jdbc.query("""
                SELECT i.loan_id, i.installment_no, i.due_date, i.principal_due
                  FROM core.installment i JOIN core.loan l ON l.loan_id = i.loan_id
                 WHERE l.disbursement_date <= :cutoff AND i.due_date <= :cutoff
                """, params, (rs, i) -> new SourceSnapshot.Installment(rs.getLong("loan_id"),
                rs.getInt("installment_no"), rs.getObject("due_date", LocalDate.class), rs.getBigDecimal("principal_due")));
        var payments = jdbc.query("""
                SELECT p.loan_id, p.installment_no, p.payment_date, p.principal_paid
                  FROM core.payment p JOIN core.loan l ON l.loan_id = p.loan_id
                 WHERE l.disbursement_date <= :cutoff AND p.payment_date <= :cutoff
                """, params, (rs, i) -> new SourceSnapshot.Payment(rs.getLong("loan_id"),
                rs.getInt("installment_no"), rs.getObject("payment_date", LocalDate.class), rs.getBigDecimal("principal_paid")));
        var collaterals = jdbc.query("""
                SELECT c.loan_id, c.collateral_type, c.preferred, c.appraised_value
                  FROM core.collateral c JOIN core.loan l ON l.loan_id = c.loan_id
                 WHERE l.disbursement_date <= :cutoff
                """, params, (rs, i) -> new SourceSnapshot.Collateral(rs.getLong("loan_id"),
                rs.getString("collateral_type"), rs.getBoolean("preferred"), rs.getBigDecimal("appraised_value")));
        return new SourceSnapshot(debtors, loans, installments, payments, collaterals);
    }
}
