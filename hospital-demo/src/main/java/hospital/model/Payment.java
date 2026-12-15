package hospital.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A receipt row.
 *
 * @param paymentId receipt number
 *
 * @param visitId visit identifier
 *
 * @param patientId patient identifier
 *
 * @param patientName read-model patient name
 *
 * @param paidOn payment date
 *
 * @param amount payment amount
 *
 * @param method payment method
 */
public record Payment(int paymentId, int visitId, String patientId, String patientName,
                      LocalDate paidOn, BigDecimal amount, PaymentMethod method) {
}
