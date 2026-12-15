package hospital.model;

import java.math.BigDecimal;

/**
 * A physical bed and its ward/rate details.
 *
 * @param bedId bed identifier
 *
 * @param wardId ward identifier
 *
 * @param wardName read-model ward name
 *
 * @param comfortTier ward comfort tier
 *
 * @param severityTier ward severity tier
 *
 * @param dailyRate nightly rate snapshot
 *
 * @param label bed label
 *
 * @param free whether the bed is currently free
 */
public record Bed(int bedId, int wardId, String wardName, ComfortTier comfortTier,
                  SeverityTier severityTier, BigDecimal dailyRate, String label, boolean free) {
}
