package hospital.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A consultation recorded during a visit.
 *
 * @param consultationId consultation identifier
 *
 * @param visitId visit identifier
 *
 * @param doctorId doctor identifier
 *
 * @param doctorName read-model doctor name
 *
 * @param specialtyName read-model specialty name
 *
 * @param consultedOn consultation date
 *
 * @param feeCharged snapshotted consultation fee
 */
public record Consultation(int consultationId, int visitId, int doctorId, String doctorName,
                           String specialtyName, LocalDate consultedOn, BigDecimal feeCharged) {
}
