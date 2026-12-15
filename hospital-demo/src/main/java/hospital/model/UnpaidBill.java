package hospital.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A closed visit with an outstanding balance.
 *
 * @param visitId visit identifier
 *
 * @param patientId patient identifier
 *
 * @param patientName read-model patient name
 *
 * @param visitDate visit date
 *
 * @param total bill total
 *
 * @param insuranceCovered insurer share
 *
 * @param paid total paid to date
 *
 * @param balance outstanding balance
 *
 * @param status derived payment status
 */
public record UnpaidBill(int visitId, String patientId, String patientName, LocalDate visitDate,
                         BigDecimal total, BigDecimal insuranceCovered, BigDecimal paid,
                         BigDecimal balance, PaymentStatus status) {
}
