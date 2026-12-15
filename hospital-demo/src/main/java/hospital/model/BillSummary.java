package hospital.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * A calculated bill, optionally enriched with payments.
 *
 * @param lines bill lines
 *
 * @param subtotal sum of line totals
 *
 * @param surcharge emergency surcharge
 *
 * @param insuranceCovered insurer share
 *
 * @param total subtotal plus surcharge
 *
 * @param paidCash cash paid to date
 *
 * @param paidInsurance insurance paid to date
 */
public record BillSummary(List<BillLine> lines, BigDecimal subtotal, BigDecimal surcharge,
                          BigDecimal insuranceCovered, BigDecimal total,
                          BigDecimal paidCash, BigDecimal paidInsurance) {

    /** @return the patient's share of the total */
    public BigDecimal patientShare() {
        return total.subtract(insuranceCovered).max(BigDecimal.ZERO);
    }

    /** @return the insurer's expected share */
    public BigDecimal insurerShare() {
        return insuranceCovered;
    }

    /** @return the patient amount still outstanding */
    public BigDecimal patientRemaining() {
        return patientShare().subtract(paidCash).max(BigDecimal.ZERO);
    }

    /** @return the insurer amount still outstanding */
    public BigDecimal insurerRemaining() {
        return insurerShare().subtract(paidInsurance).max(BigDecimal.ZERO);
    }

    /** @return total minus all recorded payments */
    public BigDecimal balance() {
        return total.subtract(paidCash).subtract(paidInsurance);
    }

    /** @return derived settlement state */
    public PaymentStatus status() {
        if (balance().signum() <= 0) {
            return PaymentStatus.PAID;
        }
        if (paidCash.add(paidInsurance).signum() > 0) {
            return PaymentStatus.PARTIAL;
        }
        return PaymentStatus.UNPAID;
    }

    /**
     * Returns a copy with payment totals attached.
     *
     * @param cash total cash paid
     * @param insurance total insurance paid
     * @return the enriched summary
     */
    public BillSummary withPayments(BigDecimal cash, BigDecimal insurance) {
        return new BillSummary(lines, subtotal, surcharge, insuranceCovered, total, cash, insurance);
    }
}
