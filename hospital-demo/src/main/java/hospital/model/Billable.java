package hospital.model;

/** A model that can calculate a bill. */
public interface Billable {

    /**
     * Calculates the bill from the supplied charges and settings.
     *
     * @param input charges, bed rate, and billing percentages
     * @return the calculated bill
     */
    BillSummary calculateBill(BillingInput input);
}
