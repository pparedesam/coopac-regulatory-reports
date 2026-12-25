package dev.pparedes.coopacreports.domain;

/**
 * One row of the classification rule table: inclusive upper bounds of days past due
 * for each category. Anything above {@code dudoso} is {@link RiskCategory#PERDIDA}.
 */
public record ClassificationThresholds(int normal, int cpp, int deficiente, int dudoso) {

    public ClassificationThresholds {
        if (normal < 0 || !(normal < cpp && cpp < deficiente && deficiente < dudoso)) {
            throw new IllegalArgumentException(
                    "Thresholds must be non-negative and strictly increasing: %d < %d < %d < %d"
                            .formatted(normal, cpp, deficiente, dudoso));
        }
    }

    public RiskCategory classify(int daysPastDue) {
        if (daysPastDue <= normal) return RiskCategory.NORMAL;
        if (daysPastDue <= cpp) return RiskCategory.CPP;
        if (daysPastDue <= deficiente) return RiskCategory.DEFICIENTE;
        if (daysPastDue <= dudoso) return RiskCategory.DUDOSO;
        return RiskCategory.PERDIDA;
    }
}
