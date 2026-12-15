package hospital.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Printable receipt data.
 *
 * @param paymentId receipt number
 *
 * @param patientId patient identifier
 *
 * @param patientName read-model patient name
 *
 * @param visitId visit identifier
 *
 * @param visitDate visit date
 *
 * @param paidOn payment date
 *
 * @param method payment method
 *
 * @param amount payment amount
 *
 * @param total bill total
 *
 * @param insuranceCovered insurer share
 *
 * @param paidCash cash paid to date
 *
 * @param paidInsurance insurance paid to date
 */
public record ReceiptView(int paymentId, String patientId, String patientName, int visitId,
                          LocalDate visitDate, LocalDate paidOn, PaymentMethod method,
                          BigDecimal amount, BigDecimal total, BigDecimal insuranceCovered,
                          BigDecimal paidCash, BigDecimal paidInsurance) {

    /** @return remaining bill balance after all payments */
    public BigDecimal balance() {
        return total.subtract(paidCash).subtract(paidInsurance);
    }
}
