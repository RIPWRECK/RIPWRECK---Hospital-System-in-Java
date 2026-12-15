package hospital.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * Inputs needed to calculate a visit bill.
 *
 * @param consultations consultations to charge
 *
 * @param drugs dispensed drugs to charge
 *
 * @param services performed services to charge
 *
 * @param bedRate bed rate, or {@code null}
 *
 * @param surchargePercent emergency surcharge percentage
 *
 * @param coveragePercent insurance coverage percentage
 *
 * @param patientPaymentMethod patient payment method
 */
public record BillingInput(List<Consultation> consultations, List<VisitDrug> drugs,
                           List<VisitService> services, BedRate bedRate,
                           BigDecimal surchargePercent, BigDecimal coveragePercent,
                           PaymentMethod patientPaymentMethod) {

    /** @return {@code true} when the patient is insured */
    public boolean insured() {
        return patientPaymentMethod == PaymentMethod.INSURANCE;
    }
}
