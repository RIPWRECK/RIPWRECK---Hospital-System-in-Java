package hospital.model;

import java.math.BigDecimal;

/**
 * A medical specialty and its standard consultation fee.
 *
 * @param specialtyId specialty identifier
 *
 * @param name specialty name
 *
 * @param consultationFee standard consultation fee
 */
public record Specialty(int specialtyId, String name, BigDecimal consultationFee) {
}
