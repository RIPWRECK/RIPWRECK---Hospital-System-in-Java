package hospital.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** A visit, including admission, medical-record, and bill data. */
public abstract class Visit implements Billable {

    private final int visitId;
    private final Patient patient;
    private final LocalDate visitDate;
    private final String reason;
    private final VisitStatus status;
    private final Integer priorityLevel;
    private final Disposition disposition;
    private final Integer bedId;
    private final String bedLabel;
    private final LocalDate admittedOn;
    private final LocalDate dischargedOn;
    private final String complaint;
    private final String diagnosis;
    private final String treatmentNotes;
    private final String dischargeSummary;
    private final LocalDate issuedOn;
    private final BigDecimal subtotal;
    private final BigDecimal surcharge;
    private final BigDecimal insuranceCovered;
    private final BigDecimal total;

    /**
     * Creates a visit.
     *
     * @param visitId database identifier, or {@code 0}
     * @param patient patient
     * @param visitDate visit date
     * @param reason reason for the visit
     * @param status lifecycle state
     * @param priorityLevel emergency priority, or {@code null}
     * @param disposition emergency outcome, or {@code null}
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
     * @param surcharge emergency surcharge, or {@code null}
     * @param insuranceCovered insurer share, or {@code null}
     * @param total bill total, or {@code null}
     */
    protected Visit(int visitId, Patient patient, LocalDate visitDate, String reason,
                    VisitStatus status, Integer priorityLevel, Disposition disposition,
                    Integer bedId, String bedLabel, LocalDate admittedOn, LocalDate dischargedOn,
                    String complaint, String diagnosis, String treatmentNotes,
                    String dischargeSummary, LocalDate issuedOn, BigDecimal subtotal,
                    BigDecimal surcharge, BigDecimal insuranceCovered, BigDecimal total) {
        this.visitId = visitId;
        this.patient = patient;
        this.visitDate = visitDate;
        this.reason = reason;
        this.status = status;
        this.priorityLevel = priorityLevel;
        this.disposition = disposition;
        this.bedId = bedId;
        this.bedLabel = bedLabel;
        this.admittedOn = admittedOn;
        this.dischargedOn = dischargedOn;
        this.complaint = complaint;
        this.diagnosis = diagnosis;
        this.treatmentNotes = treatmentNotes;
        this.dischargeSummary = dischargeSummary;
        this.issuedOn = issuedOn;
        this.subtotal = subtotal;
        this.surcharge = surcharge;
        this.insuranceCovered = insuranceCovered;
        this.total = total;
    }

    /** @return visit identifier */
    public int visitId() {
        return visitId;
    }

    /** @return patient */
    public Patient patient() {
        return patient;
    }

    /** @return visit date */
    public LocalDate visitDate() {
        return visitDate;
    }

    /** @return reason for the visit */
    public String reason() {
        return reason;
    }

    /** @return lifecycle state */
    public VisitStatus status() {
        return status;
    }

    /** @return emergency priority, or {@code null} */
    public Integer priorityLevel() {
        return priorityLevel;
    }

    /** @return emergency outcome, or {@code null} */
    public Disposition disposition() {
        return disposition;
    }

    /** @return bed identifier, or {@code null} */
    public Integer bedId() {
        return bedId;
    }

    /** @return bed label, or {@code null} */
    public String bedLabel() {
        return bedLabel;
    }

    /** @return admission date, or {@code null} */
    public LocalDate admittedOn() {
        return admittedOn;
    }

    /** @return discharge date, or {@code null} */
    public LocalDate dischargedOn() {
        return dischargedOn;
    }

    /** @return medical complaint */
    public String complaint() {
        return complaint;
    }

    /** @return diagnosis */
    public String diagnosis() {
        return diagnosis;
    }

    /** @return treatment notes */
    public String treatmentNotes() {
        return treatmentNotes;
    }

    /** @return discharge summary */
    public String dischargeSummary() {
        return dischargeSummary;
    }

    /** @return bill issue date, or {@code null} */
    public LocalDate issuedOn() {
        return issuedOn;
    }

    /** @return bill subtotal, or {@code null} */
    public BigDecimal subtotal() {
        return subtotal;
    }

    /** @return emergency surcharge, or {@code null} */
    public BigDecimal surcharge() {
        return surcharge;
    }

    /** @return insurer share, or {@code null} */
    public BigDecimal insuranceCovered() {
        return insuranceCovered;
    }

    /** @return bill total, or {@code null} */
    public BigDecimal total() {
        return total;
    }

    /** @return number of charged nights */
    public int nights() {
        if (admittedOn == null || dischargedOn == null) {
            return 0;
        }
        long days = ChronoUnit.DAYS.between(admittedOn, dischargedOn);
        return (int) Math.max(0, days);
    }

    /** @return {@code true} when a bed is attached */
    public boolean isAdmitted() {
        return bedId != null;
    }

    /** @return {@code true} when the visit is open */
    public boolean isOpen() {
        return status == VisitStatus.OPEN;
    }

    /** @return {@code true} when a bill has been issued */
    public boolean isBilled() {
        return issuedOn != null;
    }

    /** @return the concrete visit type */
    public abstract VisitType type();

    /** @return a screen label for the concrete visit type */
    public abstract String typeLabel();

    /** {@inheritDoc} */
    @Override
    public abstract BillSummary calculateBill(BillingInput input);

    /**
     * Builds consultation, drug, and service lines.
     *
     * @param input charge data
     * @return mutable line list
     */
    protected List<BillLine> standardLines(BillingInput input) {
        List<BillLine> lines = new ArrayList<>();
        for (Consultation consultation : input.consultations()) {
            lines.add(BillLine.of(BillItemType.CONSULTATION,
                    "Consultation — " + consultation.doctorName() + " (" + consultation.specialtyName() + ")",
                    1, consultation.feeCharged()));
        }
        for (VisitDrug drug : input.drugs()) {
            lines.add(BillLine.of(BillItemType.DRUG,
                    drug.drugName() + " (" + drug.unit() + ")",
                    drug.quantity(), drug.unitPriceCharged()));
        }
        for (VisitService service : input.services()) {
            lines.add(BillLine.of(BillItemType.SERVICE,
                    service.serviceName(), service.quantity(), service.unitPriceCharged()));
        }
        return lines;
    }

    /**
     * Builds the bed line when at least one night was charged.
     *
     * @param rate bed rate, or {@code null}
     * @return the bed line, if any
     */
    protected Optional<BillLine> bedLine(BedRate rate) {
        if (rate == null || bedLabel == null || nights() <= 0) {
            return Optional.empty();
        }
        String description = "Bed " + bedLabel + " (" + rate.comfortTier() + ", " + rate.severityTier() + ")";
        return Optional.of(BillLine.of(BillItemType.BED, description, nights(), rate.dailyRate()));
    }

    /**
     * Turns lines and a surcharge into a bill summary.
     *
     * @param lines bill lines
     * @param surcharge emergency surcharge
     * @param input billing inputs
     * @return the summary
     */
    protected BillSummary summarise(List<BillLine> lines, BigDecimal surcharge, BillingInput input) {
        BigDecimal lineSubtotal = lines.stream()
                .map(BillLine::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal safeSurcharge = surcharge.setScale(2, RoundingMode.HALF_UP);
        BigDecimal billTotal = lineSubtotal.add(safeSurcharge).setScale(2, RoundingMode.HALF_UP);
        BigDecimal covered = BigDecimal.ZERO.setScale(2);
        if (input.insured()) {
            covered = billTotal.multiply(input.coveragePercent())
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            if (covered.compareTo(billTotal) > 0) {
                covered = billTotal;
            }
        }
        return new BillSummary(List.copyOf(lines), lineSubtotal, safeSurcharge, covered, billTotal,
                BigDecimal.ZERO.setScale(2), BigDecimal.ZERO.setScale(2));
    }

    /**
     * Rounds money to two decimals.
     *
     * @param value value
     * @return rounded value
     */
    protected static BigDecimal round(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
