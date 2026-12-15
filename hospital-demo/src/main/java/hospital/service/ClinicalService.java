package hospital.service;

import hospital.dao.StaffDao;
import hospital.dao.VisitDao;
import hospital.db.Database;
import hospital.error.AppException;
import hospital.error.NotFoundException;
import hospital.error.ValidationException;
import hospital.model.Consultation;
import hospital.model.Doctor;
import hospital.model.HealthcareWorker;
import hospital.model.StaffAssignment;
import hospital.model.Visit;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/** Clinical assignments, consultations, and medical documentation. */
public final class ClinicalService {

    private final Database database;
    private final VisitDao visits;
    private final StaffDao staff;

    /**
     * Creates a clinical service.
     *
     * @param database database
     * @param visits visit DAO
     * @param staff staff DAO
     */
    public ClinicalService(Database database, VisitDao visits, StaffDao staff) {
        this.database = database;
        this.visits = visits;
        this.staff = staff;
    }

    /**
     * Assigns a staff member to an open, unbilled visit. Duplicate assignments are rejected by the
     * unique constraint.
     *
     * @param visitId visit identifier
     * @param staffId staff identifier
     */
    public void assignStaff(int visitId, int staffId) {
        try {
            database.transaction(connection -> {
                requireOpenVisit(connection, visitId);
                staff.find(connection, staffId)
                        .orElseThrow(() -> new ValidationException("Staff member not found"));
                visits.assign(connection, visitId, staffId, LocalDate.now());
                return null;
            });
        } catch (SQLException ex) {
            throw failure("Could not assign staff", ex);
        }
    }

    /**
     * Lists a visit's staff assignments.
     *
     * @param visitId visit identifier
     * @return assignments
     */
    public List<StaffAssignment> assignments(int visitId) {
        try {
            return database.read(connection -> visits.assignments(connection, visitId));
        } catch (SQLException ex) {
            throw failure("Could not load assignments", ex);
        }
    }

    /**
     * Records a consultation with a general or specialist doctor. The fee is snapshotted from the
     * doctor's specialty; dentists and opticians cannot record consultations.
     *
     * @param visitId visit identifier
     * @param doctorId doctor identifier
     * @param consultedOn consultation date
     */
    public void addConsultation(int visitId, int doctorId, LocalDate consultedOn) {
        LocalDate date = consultedOn == null ? LocalDate.now() : consultedOn;
        try {
            database.transaction(connection -> {
                requireOpenVisit(connection, visitId);
                HealthcareWorker worker = staff.find(connection, doctorId)
                        .orElseThrow(() -> new ValidationException("Doctor not found"));
                if (!(worker instanceof Doctor doctor) || !doctor.performsConsultations()) {
                    throw new ValidationException("Only general and specialist doctors can record consultations");
                }
                visits.addConsultation(connection, visitId, doctorId, date, doctor.consultationFee());
                return null;
            });
        } catch (SQLException ex) {
            throw failure("Could not record consultation", ex);
        }
    }

    /**
     * Lists a visit's consultations.
     *
     * @param visitId visit identifier
     * @return consultations
     */
    public List<Consultation> consultations(int visitId) {
        try {
            return database.read(connection -> visits.consultations(connection, visitId));
        } catch (SQLException ex) {
            throw failure("Could not load consultations", ex);
        }
    }

    /**
     * Saves the visit's complaint, diagnosis, treatment notes, and discharge summary.
     *
     * @param visitId visit identifier
     * @param complaint complaint
     * @param diagnosis diagnosis
     * @param treatmentNotes treatment notes
     * @param dischargeSummary discharge summary
     */
    public void saveMedicalRecord(int visitId, String complaint, String diagnosis,
                                  String treatmentNotes, String dischargeSummary) {
        try {
            database.transaction(connection -> {
                requireOpenVisit(connection, visitId);
                visits.updateMedical(connection, visitId, optional(complaint), optional(diagnosis),
                        optional(treatmentNotes), optional(dischargeSummary));
                return null;
            });
        } catch (SQLException ex) {
            throw failure("Could not save medical record", ex);
        }
    }

    /**
     * Lists all staff.
     *
     * @return staff
     */
    public List<HealthcareWorker> allStaff() {
        try {
            return database.read(staff::all);
        } catch (SQLException ex) {
            throw failure("Could not load staff", ex);
        }
    }

    /**
     * Lists doctors who can record consultations.
     *
     * @return general and specialist doctors
     */
    public List<Doctor> consultingDoctors() {
        try {
            return database.read(staff::consultingDoctors);
        } catch (SQLException ex) {
            throw failure("Could not load doctors", ex);
        }
    }

    private Visit requireOpenVisit(java.sql.Connection connection, int visitId) throws SQLException {
        Visit visit = visits.lock(connection, visitId)
                .orElseThrow(() -> new NotFoundException("Visit not found"));
        if (!visit.isOpen() || visit.isBilled()) {
            throw new ValidationException("The visit is closed and cannot be changed");
        }
        return visit;
    }

    private static String optional(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private static AppException failure(String message, SQLException ex) {
        if (ex.getSQLState() != null && ex.getSQLState().startsWith("23")) {
            return new ValidationException("The request conflicts with existing data");
        }
        return new AppException(500, message, ex);
    }
}
