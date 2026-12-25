package dev.pparedes.coopacreports.infrastructure.demo;

import dev.pparedes.coopacreports.application.ReportingPeriod;
import dev.pparedes.coopacreports.domain.CreditType;
import dev.pparedes.coopacreports.domain.DocumentRules;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Fills the core-banking source with a realistic, reproducible portfolio: mixed credit types,
 * multi-loan debtors, a delinquency curve, collateral, and a small share of deliberate data defects
 * so the validation report has something to say.
 */
public class SyntheticPortfolioGenerator {

    private static final String[] FIRST = {"JOSE", "MARIA", "LUIS", "ROSA", "CARLOS", "ANA", "JUAN", "CARMEN",
            "JORGE", "ELENA", "MIGUEL", "LUCIA", "PEDRO", "SOFIA", "VICTOR", "NANCY", "CESAR", "GLADYS"};
    private static final String[] LAST = {"QUISPE", "FLORES", "SANCHEZ", "RODRIGUEZ", "GARCIA", "MAMANI",
            "HUAMAN", "CHAVEZ", "TORRES", "RAMOS", "VASQUEZ", "CASTILLO", "MENDOZA", "ROJAS", "PAREDES", "NUNEZ"};
    private static final String[] BUSINESS = {"COMERCIAL", "INVERSIONES", "AGROINDUSTRIAS", "TRANSPORTES",
            "DISTRIBUIDORA", "SERVICIOS GENERALES", "CONFECCIONES", "FERRETERIA"};
    private static final double DEFECT_RATE = 0.025;

    private final JdbcTemplate jdbc;

    public SyntheticPortfolioGenerator(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record Result(int debtors, int loans, int installments, int payments, int collaterals) {
    }

    public boolean sourceIsEmpty() {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM core.loan", Integer.class);
        return count == null || count == 0;
    }

    public Result generate(int loanCount, ReportingPeriod asOf, long seed) {
        Random random = new Random(seed);
        LocalDate cutoff = asOf.cutoffDate();
        List<Object[]> debtors = new ArrayList<>();
        List<Object[]> loans = new ArrayList<>();
        List<Object[]> installments = new ArrayList<>();
        List<Object[]> payments = new ArrayList<>();
        List<Object[]> collaterals = new ArrayList<>();
        long paymentId = 0;

        for (int loanId = 1; loanId <= loanCount; loanId++) {
            long debtorId;
            if (!debtors.isEmpty() && random.nextDouble() < 0.25) {
                debtorId = (Long) debtors.get(random.nextInt(debtors.size()))[0];
            } else {
                debtorId = debtors.size() + 1L;
                debtors.add(newDebtor(debtorId, random));
            }

            CreditType type = pickType(random);
            BigDecimal amount = amount(type, random);
            int term = term(type, random);
            LocalDate disbursed = cutoff.minusMonths(1 + random.nextInt(Math.min(term, 36)))
                    .minusDays(random.nextInt(28));
            LocalDate maturity = disbursed.plusMonths(term);
            int targetDpd = delinquencyDays(random);
            LocalDate delinquentSince = cutoff.minusDays(targetDpd);

            Defect defect = random.nextDouble() < DEFECT_RATE ? Defect.pick(random) : Defect.NONE;
            if (defect == Defect.MATURITY_BEFORE_DISBURSEMENT) {
                maturity = disbursed.minusDays(1 + random.nextInt(30));
            }
            loans.add(new Object[]{(long) loanId, "%s-%07d".formatted(type.sourceCode(), loanId), debtorId,
                    type.sourceCode(), Date.valueOf(disbursed), Date.valueOf(maturity), amount});

            BigDecimal monthlyRate = BigDecimal.valueOf(0.01 + random.nextInt(25) / 1000.0);
            BigDecimal principalPerInstallment = amount.divide(BigDecimal.valueOf(term), 2, RoundingMode.HALF_EVEN);
            BigDecimal remaining = amount;
            BigDecimal principalPaid = BigDecimal.ZERO;
            for (int n = 1; n <= term; n++) {
                LocalDate due = disbursed.plusMonths(n);
                BigDecimal principal = n == term ? remaining : principalPerInstallment;
                BigDecimal interest = remaining.multiply(monthlyRate).setScale(2, RoundingMode.HALF_EVEN);
                installments.add(new Object[]{(long) loanId, n, Date.valueOf(due), principal, interest});
                boolean paid = !due.isAfter(cutoff) && (targetDpd == 0 || due.isBefore(delinquentSince));
                if (paid) {
                    LocalDate paidOn = due.plusDays(random.nextInt(4));
                    payments.add(new Object[]{++paymentId, (long) loanId, n, Date.valueOf(paidOn), principal, interest});
                    principalPaid = principalPaid.add(principal);
                }
                remaining = remaining.subtract(principal);
            }
            if (defect == Defect.OVERPAYMENT) {
                BigDecimal excess = amount.subtract(principalPaid).add(BigDecimal.valueOf(150));
                payments.add(new Object[]{++paymentId, (long) loanId, 1, Date.valueOf(cutoff.minusDays(3)),
                        excess, BigDecimal.ZERO});
            }

            addCollateral(collaterals, loanId, type, amount, defect, random);
            if (defect == Defect.MISSING_DOCUMENT) {
                debtors.get((int) debtorId - 1)[2] = null;
            } else if (defect == Defect.BAD_RUC) {
                Object[] d = debtors.get((int) debtorId - 1);
                String base = "20" + digits(random, 8);
                d[1] = DocumentRules.RUC;
                d[2] = base + ((DocumentRules.rucCheckDigit(base) + 1) % 10);
            }
        }

        jdbc.batchUpdate("INSERT INTO core.debtor (debtor_id, doc_type, doc_number, full_name) VALUES (?, ?, ?, ?)",
                debtors);
        jdbc.batchUpdate("INSERT INTO core.loan (loan_id, loan_number, debtor_id, product_code, disbursement_date, "
                + "maturity_date, disbursed_amount) VALUES (?, ?, ?, ?, ?, ?, ?)", loans);
        jdbc.batchUpdate("INSERT INTO core.installment (loan_id, installment_no, due_date, principal_due, interest_due) "
                + "VALUES (?, ?, ?, ?, ?)", installments);
        jdbc.batchUpdate("INSERT INTO core.payment (payment_id, loan_id, installment_no, payment_date, principal_paid, "
                + "interest_paid) VALUES (?, ?, ?, ?, ?, ?)", payments);
        jdbc.batchUpdate("INSERT INTO core.collateral (collateral_id, loan_id, collateral_type, preferred, "
                + "appraised_value) VALUES (?, ?, ?, ?, ?)", collaterals);
        return new Result(debtors.size(), loans.size(), installments.size(), payments.size(), collaterals.size());
    }

    private enum Defect {
        NONE, MISSING_DOCUMENT, BAD_RUC, MATURITY_BEFORE_DISBURSEMENT, OVERPAYMENT, COLLATERAL_WITHOUT_VALUE;

        static Defect pick(Random random) {
            Defect[] defects = values();
            return defects[1 + random.nextInt(defects.length - 1)];
        }
    }

    private static Object[] newDebtor(long id, Random random) {
        String name = LAST[random.nextInt(LAST.length)] + " " + LAST[random.nextInt(LAST.length)] + " "
                + FIRST[random.nextInt(FIRST.length)];
        if (random.nextDouble() < 0.12) {
            String base = "20" + digits(random, 8);
            String business = BUSINESS[random.nextInt(BUSINESS.length)] + " "
                    + LAST[random.nextInt(LAST.length)] + " S.A.C.";
            return new Object[]{id, DocumentRules.RUC, base + DocumentRules.rucCheckDigit(base), business};
        }
        return new Object[]{id, DocumentRules.DNI, String.valueOf(10_000_000 + random.nextInt(70_000_000)), name};
    }

    private static void addCollateral(List<Object[]> collaterals, int loanId, CreditType type, BigDecimal amount,
                                      Defect defect, Random random) {
        BigDecimal value;
        switch (type) {
            case MORTGAGE -> value = scale(amount, 1.1 + random.nextDouble() * 0.5);
            case SMALL_BUSINESS -> value = random.nextDouble() < 0.35 ? scale(amount, 0.4 + random.nextDouble() * 0.6) : null;
            default -> {
                if (random.nextDouble() < 0.2) {
                    collaterals.add(new Object[]{collaterals.size() + 1L, (long) loanId, "AVAL", false, null});
                }
                value = null;
            }
        }
        if (value == null && defect == Defect.COLLATERAL_WITHOUT_VALUE) {
            value = BigDecimal.ONE;
        }
        if (value != null) {
            String kind = type == CreditType.MORTGAGE ? "HIPOTECA" : "DEPOSITO_GARANTIA";
            collaterals.add(new Object[]{collaterals.size() + 1L, (long) loanId, kind, true,
                    defect == Defect.COLLATERAL_WITHOUT_VALUE ? null : value});
        }
    }

    private static CreditType pickType(Random random) {
        double r = random.nextDouble();
        if (r < 0.40) return CreditType.CONSUMER;
        if (r < 0.70) return CreditType.MICROENTERPRISE;
        if (r < 0.85) return CreditType.SMALL_BUSINESS;
        return CreditType.MORTGAGE;
    }

    private static BigDecimal amount(CreditType type, Random random) {
        int[] range = switch (type) {
            case CONSUMER -> new int[]{1_000, 30_000};
            case MICROENTERPRISE -> new int[]{2_000, 40_000};
            case SMALL_BUSINESS -> new int[]{30_000, 300_000};
            case MORTGAGE -> new int[]{80_000, 450_000};
        };
        int hundreds = (range[0] + random.nextInt(range[1] - range[0])) / 100;
        return BigDecimal.valueOf(hundreds * 100L).setScale(2, RoundingMode.UNNECESSARY);
    }

    private static int term(CreditType type, Random random) {
        return switch (type) {
            case CONSUMER -> 6 + random.nextInt(43);
            case MICROENTERPRISE -> 6 + random.nextInt(31);
            case SMALL_BUSINESS -> 12 + random.nextInt(49);
            case MORTGAGE -> 120 + random.nextInt(61);
        };
    }

    private static int delinquencyDays(Random random) {
        double r = random.nextDouble();
        if (r < 0.82) return 0;
        if (r < 0.90) return 1 + random.nextInt(30);
        if (r < 0.94) return 31 + random.nextInt(60);
        if (r < 0.97) return 91 + random.nextInt(275);
        return 366 + random.nextInt(355);
    }

    private static BigDecimal scale(BigDecimal amount, double factor) {
        return amount.multiply(BigDecimal.valueOf(factor)).setScale(2, RoundingMode.HALF_EVEN);
    }

    private static String digits(Random random, int count) {
        StringBuilder sb = new StringBuilder(count);
        for (int i = 0; i < count; i++) {
            sb.append(random.nextInt(10));
        }
        return sb.toString();
    }
}
