package hospital.service;

import hospital.dao.BillingDao;
import hospital.dao.CatalogueDao;
import hospital.dao.ChargeDao;
import hospital.dao.VisitDao;
import hospital.dao.WardDao;
import hospital.db.Database;
import hospital.error.AppException;
import hospital.error.NotFoundException;
import hospital.error.ValidationException;
import hospital.model.Bed;
import hospital.model.BedRate;
import hospital.model.BillLine;
import hospital.model.BillSummary;
import hospital.model.BillingInput;
import hospital.model.Consultation;
import hospital.model.Payment;
import hospital.model.PaymentMethod;
import hospital.model.ReceiptView;
import hospital.model.UnpaidBill;
import hospital.model.Visit;
import hospital.model.VisitDrug;
import hospital.model.VisitService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/** Bill generation, coverage, payments, receipts, and unpaid bills. */
public final class BillingService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final Database database;
    private final VisitDao visits;
    private final ChargeDao charges;
    private final BillingDao billing;
    private final WardDao wards;
    private final CatalogueDao catalogue;

    /**
     * Creates a billing service.
     *
     * @param database database
     * @param visits visit DAO
     * @param charges charge DAO
     * @param billing billing DAO
     * @param wards ward DAO
     * @param catalogue catalogue DAO
     */
    public BillingService(Database database, VisitDao visits, ChargeDao charges, BillingDao billing,
                          WardDao wards, CatalogueDao catalogue) {
        this.database = database;
        this.visits = visits;
        this.charges = charges;
        this.billing = billing;
        this.wards = wards;
        this.catalogue = catalogue;
    }

    /**
     * Generates a bill for a closable visit and closes it in one transaction.
     *
     * @param visitId visit identifier
     * @return generated summary
     */
    public BillSummary generate(int visitId) {
        try {
            return database.transaction(connection -> generate(connection, visitId, LocalDate.now()));
        } catch (SQLException ex) {
            throw failure("Could not generate bill", ex);
        }
    }

    /**
     * Generates a bill using an active transaction. The visit row is locked. The bill is rejected
     * when already issued or when an admitted visit has not been discharged. Its lines are
     * snapshotted from consultations, drugs, services, and the bed stay, then the visit is closed
     * with the calculated totals and issue date.
     *
     * @param connection active transaction
     * @param visitId visit identifier
     * @return generated summary
     * @throws SQLException on database failure
     */
    public BillSummary generate(Connection connection, int visitId) throws SQLException {
        return generate(connection, visitId, LocalDate.now());
    }

    BillSummary generate(Connection connection, int visitId, LocalDate issuedOn) throws SQLException {
        Visit visit = visits.lock(connection, visitId)
                .orElseThrow(() -> new NotFoundException("Visit not found"));
        if (visit.isBilled()) {
            throw new ValidationException("This visit already has a bill");
        }
        if (visit.isAdmitted() && visit.dischargedOn() == null) {
            throw new ValidationException("Discharge the visit before generating its bill");
        }
        List<Consultation> consultations = visits.consultations(connection, visitId);
        List<VisitDrug> drugs = charges.drugs(connection, visitId);
        List<VisitService> services = charges.services(connection, visitId);
        BedRate rate = null;
        if (visit.bedId() != null) {
            Bed bed = wards.bed(connection, visit.bedId())
                    .orElseThrow(() -> new ValidationException("Visit bed no longer exists"));
            rate = wards.rate(connection, bed.comfortTier(), bed.severityTier())
                    .orElseThrow(() -> new ValidationException("Bed rate is missing"));
        }
        BigDecimal surchargePercent = percentSetting(connection, "EMERGENCY_SURCHARGE_PERCENT");
        BigDecimal coveragePercent = percentSetting(connection, "INSURANCE_COVERAGE_PERCENT");
        BillingInput input = new BillingInput(consultations, drugs, services, rate,
                surchargePercent, coveragePercent, visit.patient().paymentMethod());
        BillSummary summary = visit.calculateBill(input);
        if (!summary.lines().isEmpty()) {
            billing.insertItems(connection, visitId, summary.lines());
        }
        visits.close(connection, visitId, issuedOn, summary);
        return summary;
    }

    /**
     * Loads a closed visit's bill with its lines and payments.
     *
     * @param visitId visit identifier
     * @return bill summary
     */
    public BillSummary summary(int visitId) {
        try {
            return database.read(connection -> {
                Visit visit = visits.find(connection, visitId)
                        .orElseThrow(() -> new NotFoundException("Visit not found"));
                return storedSummary(connection, visit);
            });
        } catch (SQLException ex) {
            throw failure("Could not load bill", ex);
        }
    }

    /**
     * Lists a visit's bill lines.
     *
     * @param visitId visit identifier
     * @return bill lines
     */
    public List<BillLine> items(int visitId) {
        try {
            return database.read(connection -> billing.items(connection, visitId));
        } catch (SQLException ex) {
            throw failure("Could not load bill items", ex);
        }
    }

    /**
     * Lists a visit's payments.
     *
     * @param visitId visit identifier
     * @return payments
     */
    public List<Payment> payments(int visitId) {
        try {
            return database.read(connection -> billing.payments(connection, visitId));
        } catch (SQLException ex) {
            throw failure("Could not load payments", ex);
        }
    }

    /**
     * Reports whether coverage may still be edited: the bill must exist, the patient must be
     * insured, and no payment may have been recorded.
     *
     * @param visitId visit identifier
     * @return {@code true} when coverage is editable
     */
    public boolean coverageEditable(int visitId) {
        try {
            return database.read(connection -> {
                Visit visit = visits.find(connection, visitId)
                        .orElseThrow(() -> new NotFoundException("Visit not found"));
                return visit.isBilled() && visit.patient().isInsured()
                        && !billing.hasPayments(connection, visitId);
            });
        } catch (SQLException ex) {
            throw failure("Could not check coverage", ex);
        }
    }

    /**
     * Updates insurance coverage before the first payment. Coverage is allowed only for insured
     * patients and must be between zero and the bill total.
     *
     * @param visitId visit identifier
     * @param insuranceCovered insurer share
     */
    public void setCoverage(int visitId, BigDecimal insuranceCovered) {
        BigDecimal value = money(insuranceCovered, "Coverage");
        try {
            database.transaction(connection -> {
                Visit visit = visits.lock(connection, visitId)
                        .orElseThrow(() -> new NotFoundException("Visit not found"));
                if (!visit.isBilled()) {
                    throw new ValidationException("The bill has not been generated");
                }
                if (!visit.patient().isInsured()) {
                    throw new ValidationException("Cash patients cannot have insurance coverage");
                }
                if (billing.hasPayments(connection, visitId)) {
                    throw new ValidationException("Coverage cannot change after the first payment");
                }
                if (value.compareTo(visit.total()) > 0) {
                    throw new ValidationException("Coverage cannot exceed the bill total");
                }
                visits.setCoverage(connection, visitId, value);
                return null;
            });
        } catch (SQLException ex) {
            throw failure("Could not update coverage", ex);
        }
    }

    /**
     * Records a payment. Cash is capped at the patient remainder; insurance is capped at the
     * insurer remainder and is allowed only for insured patients.
     *
     * @param visitId visit identifier
     * @param amount payment amount
     * @param method payment method
     * @return receipt number
     */
    public int pay(int visitId, BigDecimal amount, PaymentMethod method) {
        return pay(visitId, amount, method, LocalDate.now());
    }

    /**
     * Records a payment with an explicit payment date. Cash is capped at the patient remainder;
     * insurance is capped at the insurer remainder and is allowed only for insured patients.
     *
     * @param visitId visit identifier
     * @param amount payment amount
     * @param method payment method
     * @param paidOn payment date
     * @return receipt number
     */
    public int pay(int visitId, BigDecimal amount, PaymentMethod method, LocalDate paidOn) {
        BigDecimal value = money(amount, "Payment");
        if (value.signum() <= 0) {
            throw new ValidationException("Payment must be greater than zero");
        }
        if (method == null) {
            throw new ValidationException("Payment method is required");
        }
        try {
            return database.transaction(connection -> {
                Visit visit = visits.lock(connection, visitId)
                        .orElseThrow(() -> new NotFoundException("Visit not found"));
                if (!visit.isBilled()) {
                    throw new ValidationException("The bill has not been generated");
                }
                BillSummary summary = storedSummary(connection, visit);
                if (method == PaymentMethod.INSURANCE) {
                    if (!visit.patient().isInsured()) {
                        throw new ValidationException("Cash patients cannot make insurance payments");
                    }
                    if (value.compareTo(summary.insurerRemaining()) > 0) {
                        throw new ValidationException("Payment exceeds the insurer balance");
                    }
                } else if (value.compareTo(summary.patientRemaining()) > 0) {
                    throw new ValidationException("Payment exceeds the patient balance");
                }
                LocalDate date = paidOn == null ? LocalDate.now() : paidOn;
                return billing.insertPayment(connection, visitId, date, value, method);
            });
        } catch (SQLException ex) {
            throw failure("Could not record payment", ex);
        }
    }

    /**
     * Lists closed visits with an outstanding balance.
     *
     * @return unpaid and partial bills
     */
    public List<UnpaidBill> unpaidBills() {
        try {
            return database.read(billing::unpaid);
        } catch (SQLException ex) {
            throw failure("Could not load unpaid bills", ex);
        }
    }

    /**
     * Lists a patient's receipts.
     *
     * @param patientId patient identifier
     * @return receipts newest first
     */
    public List<ReceiptView> receiptsForPatient(String patientId) {
        String id = required(patientId, "Patient");
        try {
            return database.read(connection -> billing.receiptsForPatient(connection, id));
        } catch (SQLException ex) {
            throw failure("Could not load receipts", ex);
        }
    }

    /**
     * Loads one receipt.
     *
     * @param paymentId receipt number
     * @return receipt
     */
    public ReceiptView receipt(int paymentId) {
        try {
            return database.read(connection -> billing.receipt(connection, paymentId)
                    .orElseThrow(() -> new NotFoundException("Receipt not found")));
        } catch (SQLException ex) {
            throw failure("Could not load receipt", ex);
        }
    }

    private BillSummary storedSummary(Connection connection, Visit visit) throws SQLException {
        if (!visit.isBilled()) {
            throw new ValidationException("The bill has not been generated");
        }
        List<BillLine> lines = billing.items(connection, visit.visitId());
        List<Payment> payments = billing.payments(connection, visit.visitId());
        BigDecimal cash = payments.stream().filter(payment -> payment.method() == PaymentMethod.CASH)
                .map(Payment::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal insurance = payments.stream()
                .filter(payment -> payment.method() == PaymentMethod.INSURANCE)
                .map(Payment::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new BillSummary(lines, visit.subtotal(), visit.surcharge(), visit.insuranceCovered(),
                visit.total(), cash, insurance);
    }

    private BigDecimal percentSetting(Connection connection, String key) throws SQLException {
        BigDecimal value = catalogue.decimalSetting(connection, key);
        if (value.signum() < 0 || value.compareTo(HUNDRED) > 0) {
            throw new ValidationException(key + " must be between 0 and 100");
        }
        return value;
    }

    private static BigDecimal money(BigDecimal value, String label) {
        if (value == null) {
            throw new ValidationException(label + " is required");
        }
        if (value.signum() < 0) {
            throw new ValidationException(label + " cannot be negative");
        }
        try {
            return value.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException ex) {
            throw new ValidationException(label + " may have at most two decimal places");
        }
    }

    private static String required(String value, String label) {
        if (value == null || value.trim().isEmpty()) {
            throw new ValidationException(label + " is required");
        }
        return value.trim();
    }

    private static AppException failure(String message, SQLException ex) {
        return new AppException(500, message, ex);
    }
}
