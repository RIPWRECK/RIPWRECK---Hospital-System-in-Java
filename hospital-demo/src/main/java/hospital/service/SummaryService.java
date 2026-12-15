package hospital.service;

import hospital.model.Patient;
import hospital.model.ReceiptView;
import hospital.model.Service;
import hospital.model.UnpaidBill;

import java.util.List;
import java.util.Optional;

/** Read-only summary data for the landing page. */
public final class SummaryService {

    private final CatalogueService catalogue;
    private final BillingService billing;
    private final RegistrationService registration;

    /**
     * Creates a summary service.
     *
     * @param catalogue catalogue service
     * @param billing billing service
     * @param registration registration service
     */
    public SummaryService(CatalogueService catalogue, BillingService billing,
                          RegistrationService registration) {
        this.catalogue = catalogue;
        this.billing = billing;
        this.registration = registration;
    }

    /**
     * Lists available services.
     *
     * @return services
     */
    public List<Service> availableServices() {
        return catalogue.services();
    }

    /**
     * Lists closed visits with an outstanding balance.
     *
     * @return unpaid and partial bills
     */
    public List<UnpaidBill> unpaidBills() {
        return billing.unpaidBills();
    }

    /**
     * Lists a patient's receipts.
     *
     * @param patientId patient identifier
     * @return receipts
     */
    public List<ReceiptView> receiptsForPatient(String patientId) {
        return billing.receiptsForPatient(patientId);
    }

    /**
     * Loads a receipt.
     *
     * @param paymentId receipt number
     * @return receipt
     */
    public ReceiptView receipt(int paymentId) {
        return billing.receipt(paymentId);
    }

    /**
     * Finds a patient.
     *
     * @param patientId patient identifier
     * @return patient, if present
     */
    public Optional<Patient> patient(String patientId) {
        return registration.findPatient(patientId);
    }
}
