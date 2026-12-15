package hospital.model;

/**
 * A ward and its bed-rate tier.
 *
 * @param wardId ward identifier
 *
 * @param name ward name
 *
 * @param comfortTier comfort tier
 *
 * @param severityTier severity tier
 *
 * @param bedsPerRoom beds per room
 *
 * @param rate matching bed rate
 */
public record Ward(int wardId, String name, ComfortTier comfortTier, SeverityTier severityTier,
                   int bedsPerRoom, BedRate rate) {
}
