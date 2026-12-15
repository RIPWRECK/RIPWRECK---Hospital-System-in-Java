package hospital.model;

import java.math.BigDecimal;

/**
 * Nightly rate for a comfort/severity pair.
 *
 * @param comfortTier comfort tier
 *
 * @param severityTier severity tier
 *
 * @param dailyRate nightly rate
 */
public record BedRate(ComfortTier comfortTier, SeverityTier severityTier, BigDecimal dailyRate) {
}
