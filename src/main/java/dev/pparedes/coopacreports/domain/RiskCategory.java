package dev.pparedes.coopacreports.domain;

/** Debtor risk classification, ordered from best to worst. */
public enum RiskCategory {
    NORMAL(0, "Normal"),
    CPP(1, "Con problemas potenciales"),
    DEFICIENTE(2, "Deficiente"),
    DUDOSO(3, "Dudoso"),
    PERDIDA(4, "Perdida");

    private final int code;
    private final String label;

    RiskCategory(int code, String label) {
        this.code = code;
        this.label = label;
    }

    /** Numeric code reported in regulatory files (0 = Normal ... 4 = Perdida). */
    public int code() {
        return code;
    }

    public String label() {
        return label;
    }

    public static RiskCategory worst(RiskCategory a, RiskCategory b) {
        return a.compareTo(b) >= 0 ? a : b;
    }
}
