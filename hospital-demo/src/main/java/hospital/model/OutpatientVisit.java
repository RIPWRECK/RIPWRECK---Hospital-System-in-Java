package hospital.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** An outpatient visit. */
public final class OutpatientVisit extends Visit {

    /**
     * Creates an outpatient visit.
     *
     * @param visitId database identifier, or {@code 0}
     * @param patient patient
     * @param visitDate visit date
     * @param reason reason
     * @param status lifecycle state
     * @param priorityLevel unused
     * @param disposition unused
     * @param bedId bed identifier, or {@code null}
     * @param bedLabel bed label, or {@code null}
     * @param admittedOn admission date, or {@code null}
     * @param dischargedOn discharge date, or {@code null}
     * @param complaint medical complaint
     * @param diagnosis diagnosis
     * @param treatmentNotes treatment notes
     * @param dischargeSummary discharge summary
     * @param issuedOn bill issue date, or {@code null}
     * @param subtotal bill subtotal, or {@code null}
     * @param surcharge bill surcharge, or {@code null}
     * @param insuranceCovered insurer share, or {@code null}
     * @param total bill total, or {@code null}
     */
    public OutpatientVisit(int visitId, Patient patient, LocalDate visitDate, String reason,
                           VisitStatus status, Integer priorityLevel, Disposition disposition,
                           Integer bedId, String bedLabel, LocalDate admittedOn, LocalDate dischargedOn,
                           String complaint, String diagnosis, String treatmentNotes,
                           String dischargeSummary, LocalDate issuedOn, BigDecimal subtotal,
                           BigDecimal surcharge, BigDecimal insuranceCovered, BigDecimal total) {
        super(visitId, patient, visitDate, reason, status, priorityLevel, disposition, bedId, bedLabel,
                admittedOn, dischargedOn, complaint, diagnosis, treatmentNotes, dischargeSummary,
                issuedOn, subtotal, surcharge, insuranceCovered, total);
    }

    /** {@inheritDoc} */
    @Override
    public VisitType type() {
        return VisitType.OUTPATIENT;
    }

    /** {@inheritDoc} */
    @Override
    public String typeLabel() {
        return "Outpatient";
    }

    /** {@inheritDoc} */
    @Override
    public BillSummary calculateBill(BillingInput input) {
        List<BillLine> lines = standardLines(input);
        return summarise(lines, BigDecimal.ZERO, input);
    }
}
