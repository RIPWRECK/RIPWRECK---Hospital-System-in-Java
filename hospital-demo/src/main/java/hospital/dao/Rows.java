package hospital.dao;

import hospital.model.Bed;
import hospital.model.BedRate;
import hospital.model.BillLine;
import hospital.model.BillItemType;
import hospital.model.ComfortTier;
import hospital.model.Consultation;
import hospital.model.Disposition;
import hospital.model.Doctor;
import hospital.model.DoctorType;
import hospital.model.Drug;
import hospital.model.Gender;
import hospital.model.HealthcareWorker;
import hospital.model.LabTechnician;
import hospital.model.Nurse;
import hospital.model.NurseUnit;
import hospital.model.Patient;
import hospital.model.Payment;
import hospital.model.PaymentMethod;
import hospital.model.PaymentStatus;
import hospital.model.Radiographer;
import hospital.model.ReceiptView;
import hospital.model.Service;
import hospital.model.ServiceCategory;
import hospital.model.SeverityTier;
import hospital.model.Specialty;
import hospital.model.StaffAssignment;
import hospital.model.StaffType;
import hospital.model.UnpaidBill;
import hospital.model.Visit;
import hospital.model.VisitDrug;
import hospital.model.VisitService;
import hospital.model.VisitStatus;
import hospital.model.VisitType;
import hospital.model.Ward;
import hospital.model.Dentist;
import hospital.model.EmergencyVisit;
import hospital.model.GeneralDoctor;
import hospital.model.InpatientVisit;
import hospital.model.Optician;
import hospital.model.OutpatientVisit;
import hospital.model.Specialist;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;

/** Row mapping helpers shared by the DAOs. */
public final class Rows {

    private Rows() {
    }

    /** @param rs row @return patient @throws SQLException on mapping failure */
    public static Patient patient(ResultSet rs) throws SQLException {
        return new Patient(
                rs.getString("patient_id"),
                rs.getString("first_name"),
                rs.getString("last_name"),
                date(rs, "date_of_birth"),
                Gender.valueOf(rs.getString("gender")),
                rs.getString("phone"),
                date(rs, "registered_on"),
                PaymentMethod.valueOf(rs.getString("payment_method")),
                rs.getString("insurance_number"),
                rs.getString("insurance_company"));
    }

    /** @param rs row @return specialty @throws SQLException on mapping failure */
    public static Specialty specialty(ResultSet rs) throws SQLException {
        return new Specialty(rs.getInt("specialty_id"), rs.getString("name"),
                rs.getBigDecimal("consultation_fee"));
    }

    /** @param rs joined staff row @return staff member @throws SQLException on mapping failure */
    public static HealthcareWorker staff(ResultSet rs) throws SQLException {
        int staffId = rs.getInt("staff_id");
        String firstName = rs.getString("first_name");
        String lastName = rs.getString("last_name");
        LocalDate dateOfBirth = date(rs, "date_of_birth");
        Gender gender = Gender.valueOf(rs.getString("gender"));
        String phone = rs.getString("phone");
        String licence = rs.getString("licence_number");
        LocalDate hiredOn = date(rs, "hired_on");
        StaffType type = StaffType.valueOf(rs.getString("staff_type"));
        String doctorTypeValue = rs.getString("doctor_type");
        String nurseUnitValue = rs.getString("nurse_unit");
        String specialtyName = rs.getString("specialty_name");
        int specialtyId = rs.getInt("specialty_id");
        Specialty specialty = specialtyName == null ? null
                : new Specialty(specialtyId, specialtyName, rs.getBigDecimal("consultation_fee"));
        return switch (type) {
            case DOCTOR -> {
                DoctorType doctorType = DoctorType.valueOf(doctorTypeValue);
                yield switch (doctorType) {
                    case GENERAL -> new GeneralDoctor(staffId, firstName, lastName, dateOfBirth, gender,
                            phone, specialty, licence, hiredOn);
                    case SPECIALIST -> new Specialist(staffId, firstName, lastName, dateOfBirth, gender,
                            phone, specialty, licence, hiredOn);
                    case DENTIST -> new Dentist(staffId, firstName, lastName, dateOfBirth, gender,
                            phone, specialty, licence, hiredOn);
                    case OPTICIAN -> new Optician(staffId, firstName, lastName, dateOfBirth, gender,
                            phone, specialty, licence, hiredOn);
                };
            }
            case NURSE -> new Nurse(staffId, firstName, lastName, dateOfBirth, gender, phone,
                    NurseUnit.valueOf(nurseUnitValue), licence, hiredOn);
            case LAB_TECHNICIAN -> new LabTechnician(staffId, firstName, lastName, dateOfBirth, gender,
                    phone, licence, hiredOn);
            case RADIOGRAPHER -> new Radiographer(staffId, firstName, lastName, dateOfBirth, gender,
                    phone, licence, hiredOn);
        };
    }

    /** @param rs row @return bed rate @throws SQLException on mapping failure */
    public static BedRate bedRate(ResultSet rs) throws SQLException {
        return new BedRate(ComfortTier.valueOf(rs.getString("comfort_tier")),
                SeverityTier.valueOf(rs.getString("severity_tier")), rs.getBigDecimal("daily_rate"));
    }

    /** @param rs joined ward row @return ward @throws SQLException on mapping failure */
    public static Ward ward(ResultSet rs) throws SQLException {
        return new Ward(rs.getInt("ward_id"), rs.getString("ward_name"),
                ComfortTier.valueOf(rs.getString("comfort_tier")),
                SeverityTier.valueOf(rs.getString("severity_tier")),
                rs.getInt("beds_per_room"), bedRate(rs));
    }

    /** @param rs joined bed row @return bed @throws SQLException on mapping failure */
    public static Bed bed(ResultSet rs) throws SQLException {
        return new Bed(rs.getInt("bed_id"), rs.getInt("ward_id"), rs.getString("ward_name"),
                ComfortTier.valueOf(rs.getString("comfort_tier")),
                SeverityTier.valueOf(rs.getString("severity_tier")),
                rs.getBigDecimal("daily_rate"), rs.getString("bed_label"), rs.getBoolean("is_free"));
    }

    /** @param rs row @return drug @throws SQLException on mapping failure */
    public static Drug drug(ResultSet rs) throws SQLException {
        return new Drug(rs.getInt("drug_id"), rs.getString("name"), rs.getString("unit"),
                rs.getBigDecimal("unit_price"), rs.getInt("stock_quantity"));
    }

    /** @param rs row @return service @throws SQLException on mapping failure */
    public static Service service(ResultSet rs) throws SQLException {
        return new Service(rs.getInt("service_id"), rs.getString("code"), rs.getString("name"),
                ServiceCategory.valueOf(rs.getString("category")), rs.getString("sub_category"),
                rs.getBigDecimal("price"));
    }

    /** @param rs joined visit-drug row @return dispensed drug @throws SQLException on mapping failure */
    public static VisitDrug visitDrug(ResultSet rs) throws SQLException {
        return new VisitDrug(rs.getInt("visit_drug_id"), rs.getInt("visit_id"), rs.getInt("drug_id"),
                rs.getString("drug_name"), rs.getString("unit"), rs.getInt("quantity"),
                rs.getBigDecimal("unit_price_charged"), date(rs, "dispensed_on"));
    }

    /** @param rs joined visit-service row @return performed service @throws SQLException on mapping failure */
    public static VisitService visitService(ResultSet rs) throws SQLException {
        return new VisitService(rs.getInt("visit_service_id"), rs.getInt("visit_id"),
                rs.getInt("service_id"), rs.getString("service_code"), rs.getString("service_name"),
                rs.getInt("performed_by"), rs.getString("performed_by_name"), rs.getInt("quantity"),
                rs.getBigDecimal("unit_price_charged"));
    }

    /** @param rs joined assignment row @return assignment @throws SQLException on mapping failure */
    public static StaffAssignment assignment(ResultSet rs) throws SQLException {
        return new StaffAssignment(rs.getInt("assignment_id"), rs.getInt("visit_id"),
                rs.getInt("staff_id"), rs.getString("staff_name"),
                StaffType.valueOf(rs.getString("staff_type")), date(rs, "assigned_on"));
    }

    /** @param rs joined consultation row @return consultation @throws SQLException on mapping failure */
    public static Consultation consultation(ResultSet rs) throws SQLException {
        return new Consultation(rs.getInt("consultation_id"), rs.getInt("visit_id"),
                rs.getInt("doctor_id"), rs.getString("doctor_name"), rs.getString("specialty_name"),
                date(rs, "consulted_on"), rs.getBigDecimal("fee_charged"));
    }

    /** @param rs joined payment row @return payment @throws SQLException on mapping failure */
    public static Payment payment(ResultSet rs) throws SQLException {
        return new Payment(rs.getInt("payment_id"), rs.getInt("visit_id"), rs.getString("patient_id"),
                rs.getString("patient_name"), date(rs, "paid_on"), rs.getBigDecimal("amount"),
                PaymentMethod.valueOf(rs.getString("method")));
    }

    /** @param rs bill item row @return bill line @throws SQLException on mapping failure */
    public static BillLine billLine(ResultSet rs) throws SQLException {
        return new BillLine(BillItemType.valueOf(rs.getString("item_type")),
                rs.getString("description"), rs.getInt("quantity"), rs.getBigDecimal("unit_price"),
                rs.getBigDecimal("line_total"));
    }

    /** @param rs joined receipt row @return receipt @throws SQLException on mapping failure */
    public static ReceiptView receipt(ResultSet rs) throws SQLException {
        return new ReceiptView(rs.getInt("payment_id"), rs.getString("patient_id"),
                rs.getString("patient_name"), rs.getInt("visit_id"), date(rs, "visit_date"),
                date(rs, "paid_on"), PaymentMethod.valueOf(rs.getString("method")),
                rs.getBigDecimal("amount"), rs.getBigDecimal("total"),
                rs.getBigDecimal("insurance_covered"), rs.getBigDecimal("paid_cash"),
                rs.getBigDecimal("paid_insurance"));
    }

    /** @param rs unpaid row @return unpaid bill @throws SQLException on mapping failure */
    public static UnpaidBill unpaidBill(ResultSet rs) throws SQLException {
        return new UnpaidBill(rs.getInt("visit_id"), rs.getString("patient_id"),
                rs.getString("patient_name"), date(rs, "visit_date"), rs.getBigDecimal("total"),
                rs.getBigDecimal("insurance_covered"), rs.getBigDecimal("paid"),
                rs.getBigDecimal("balance"), PaymentStatus.valueOf(rs.getString("payment_status")));
    }

    /** @param rs joined visit row @param patient visit patient @return visit @throws SQLException on mapping failure */
    public static Visit visit(ResultSet rs, Patient patient) throws SQLException {
        VisitType type = VisitType.valueOf(rs.getString("visit_type"));
        Integer priority = integer(rs, "priority_level");
        Disposition disposition = disposition(rs);
        Integer bedId = integer(rs, "bed_id");
        String bedLabel = rs.getString("bed_label");
        LocalDate visitDate = date(rs, "visit_date");
        String reason = rs.getString("reason");
        VisitStatus status = VisitStatus.valueOf(rs.getString("status"));
        LocalDate admittedOn = date(rs, "admitted_on");
        LocalDate dischargedOn = date(rs, "discharged_on");
        String complaint = rs.getString("complaint");
        String diagnosis = rs.getString("diagnosis");
        String treatmentNotes = rs.getString("treatment_notes");
        String dischargeSummary = rs.getString("discharge_summary");
        LocalDate issuedOn = date(rs, "issued_on");
        BigDecimal subtotal = rs.getBigDecimal("subtotal");
        BigDecimal surcharge = rs.getBigDecimal("surcharge");
        BigDecimal covered = rs.getBigDecimal("insurance_covered");
        BigDecimal total = rs.getBigDecimal("total");
        int visitId = rs.getInt("visit_id");
        return switch (type) {
            case OUTPATIENT -> new OutpatientVisit(visitId, patient, visitDate, reason, status, priority,
                    disposition, bedId, bedLabel, admittedOn, dischargedOn, complaint, diagnosis,
                    treatmentNotes, dischargeSummary, issuedOn, subtotal, surcharge, covered, total);
            case INPATIENT -> new InpatientVisit(visitId, patient, visitDate, reason, status, priority,
                    disposition, bedId, bedLabel, admittedOn, dischargedOn, complaint, diagnosis,
                    treatmentNotes, dischargeSummary, issuedOn, subtotal, surcharge, covered, total);
            case EMERGENCY -> new EmergencyVisit(visitId, patient, visitDate, reason, status, priority,
                    disposition, bedId, bedLabel, admittedOn, dischargedOn, complaint, diagnosis,
                    treatmentNotes, dischargeSummary, issuedOn, subtotal, surcharge, covered, total);
        };
    }

    private static Disposition disposition(ResultSet rs) throws SQLException {
        String value = rs.getString("disposition");
        return value == null ? null : Disposition.valueOf(value);
    }

    private static Integer integer(ResultSet rs, String column) throws SQLException {
        int value = rs.getInt(column);
        return rs.wasNull() ? null : value;
    }

    private static LocalDate date(ResultSet rs, String column) throws SQLException {
        java.sql.Date value = rs.getDate(column);
        return value == null ? null : value.toLocalDate();
    }
}
