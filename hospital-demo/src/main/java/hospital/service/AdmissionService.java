package hospital.service;

import hospital.dao.PatientDao;
import hospital.dao.VisitDao;
import hospital.dao.WardDao;
import hospital.db.Database;
import hospital.error.AppException;
import hospital.error.NotFoundException;
import hospital.error.ValidationException;
import hospital.model.Bed;
import hospital.model.Disposition;
import hospital.model.EmergencyVisit;
import hospital.model.InpatientVisit;
import hospital.model.OutpatientVisit;
import hospital.model.Patient;
import hospital.model.Visit;
import hospital.model.VisitType;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Visit opening, admission, discharge, and closing. */
public final class AdmissionService {

    private final Database database;
    private final VisitDao visits;
    private final WardDao wards;
    private final PatientDao patients;
    private final BillingService billing;

    /**
     * Creates an admission service.
     *
     * @param database database
     * @param visits visit DAO
     * @param wards ward DAO
     * @param patients patient DAO
     * @param billing billing service
     */
    public AdmissionService(Database database, VisitDao visits, WardDao wards, PatientDao patients,
                            BillingService billing) {
        this.database = database;
        this.visits = visits;
        this.wards = wards;
        this.patients = patients;
        this.billing = billing;
    }

    /**
     * Opens a visit for an existing patient. Emergency visits require a priority from 1 to 5;
     * non-emergency visits must not have one. The reason is optional. Billing values start null and
     * the status starts {@code OPEN}.
     *
     * @param registration visit input
     * @return the created visit
     */
    public Visit openVisit(VisitRegistration registration) {
        if (registration == null) {
            throw new ValidationException("Visit details are required");
        }
        String patientId = required(registration.patientId(), "Patient");
        VisitType type = registration.visitType();
        if (type == null) {
            throw new ValidationException("Visit type is required");
        }
        Integer priority = registration.priorityLevel();
        if (type == VisitType.EMERGENCY) {
            if (priority == null || priority < 1 || priority > 5) {
                throw new ValidationException("Emergency priority must be between 1 and 5");
            }
        } else if (priority != null) {
            throw new ValidationException("Only emergency visits have a priority");
        }
        LocalDate date = registration.visitDate() == null ? LocalDate.now() : registration.visitDate();
        String reason = optional(registration.reason());
        try {
            return database.transaction(connection -> {
                Patient patient = patients.find(connection, patientId)
                        .orElseThrow(() -> new ValidationException("Patient not found"));
                Visit visit = switch (type) {
                    case OUTPATIENT -> new OutpatientVisit(0, patient, date, reason, hospital.model.VisitStatus.OPEN,
                            null, null, null, null, null, null, null, null, null, null, null,
                            null, null, null, null);
                    case INPATIENT -> new InpatientVisit(0, patient, date, reason, hospital.model.VisitStatus.OPEN,
                            null, null, null, null, null, null, null, null, null, null, null,
                            null, null, null, null);
                    case EMERGENCY -> new EmergencyVisit(0, patient, date, reason, hospital.model.VisitStatus.OPEN,
                            priority, null, null, null, null, null, null, null, null, null, null,
                            null, null, null, null);
                };
                int visitId = visits.insert(connection, visit);
                return visits.find(connection, visitId)
                        .orElseThrow(() -> new AppException("Visit was inserted but could not be read"));
            });
        } catch (SQLException ex) {
            throw failure("Could not open visit", ex);
        }
    }

    /**
     * Admits an open, unbilled visit to a free bed. The visit and bed rows are locked in one
     * transaction. Outpatients become inpatients; emergencies stay emergency and receive the
     * {@code ADMITTED} disposition.
     *
     * @param visitId visit identifier
     * @param bedId bed identifier
     * @param admittedOn admission date
     */
    public void admit(int visitId, int bedId, LocalDate admittedOn) {
        LocalDate date = admittedOn == null ? LocalDate.now() : admittedOn;
        try {
            database.transaction(connection -> {
                Visit visit = visits.lock(connection, visitId)
                        .orElseThrow(() -> new NotFoundException("Visit not found"));
                if (!visit.isOpen() || visit.isBilled()) {
                    throw new ValidationException("Only open, unbilled visits can be admitted");
                }
                if (visit.isAdmitted()) {
                    throw new ValidationException("The visit is already admitted");
                }
                Bed bed = wards.lockFreeBed(connection, bedId)
                        .orElseThrow(() -> new ValidationException("The selected bed is not free"));
                VisitType type = visit.type() == VisitType.OUTPATIENT ? VisitType.INPATIENT : visit.type();
                Disposition disposition = type == VisitType.EMERGENCY ? Disposition.ADMITTED : null;
                visits.admit(connection, visitId, bedId, date, type, disposition);
                return null;
            });
        } catch (SQLException ex) {
            throw failure("Could not admit visit", ex);
        }
    }

    /**
     * Discharges an admitted, open, unbilled visit and generates its bill in one transaction. A
     * same-day inpatient becomes an outpatient (day case); a same-day emergency stays emergency.
     * The bed stay remains on the record, but zero nights produce no bed line.
     *
     * @param visitId visit identifier
     * @param dischargedOn discharge date
     * @param disposition emergency outcome; defaults to {@code ADMITTED} for emergencies
     */
    public void discharge(int visitId, LocalDate dischargedOn, Disposition disposition) {
        LocalDate date = dischargedOn == null ? LocalDate.now() : dischargedOn;
        try {
            database.transaction(connection -> {
                Visit visit = visits.lock(connection, visitId)
                        .orElseThrow(() -> new NotFoundException("Visit not found"));
                if (!visit.isOpen() || visit.isBilled()) {
                    throw new ValidationException("Only open, unbilled visits can be discharged");
                }
                if (!visit.isAdmitted() || visit.admittedOn() == null) {
                    throw new ValidationException("The visit is not admitted");
                }
                if (visit.dischargedOn() != null) {
                    throw new ValidationException("The visit is already discharged");
                }
                if (date.isBefore(visit.admittedOn())) {
                    throw new ValidationException("Discharge date cannot be before the admission date");
                }
                VisitType type = visit.type();
                if (type == VisitType.INPATIENT && date.equals(visit.admittedOn())) {
                    type = VisitType.OUTPATIENT;
                }
                Disposition outcome = null;
                if (type == VisitType.EMERGENCY) {
                    outcome = disposition == null ? Disposition.ADMITTED : disposition;
                    if (outcome == Disposition.RELEASED) {
                        throw new ValidationException("Discharge outcomes are ADMITTED, DIED, or REFERRED");
                    }
                }
                visits.discharge(connection, visitId, date, type, outcome);
                billing.generate(connection, visitId, date);
                return null;
            });
        } catch (SQLException ex) {
            throw failure("Could not discharge visit", ex);
        }
    }

    /**
     * Closes an unbilled visit that is not admitted and generates its bill in one transaction.
     * Emergency visits require a {@code RELEASED}, {@code DIED}, or {@code REFERRED} outcome.
     *
     * @param visitId visit identifier
     * @param date issue date
     * @param disposition emergency outcome
     */
    public void closeVisit(int visitId, LocalDate date, Disposition disposition) {
        LocalDate issuedOn = date == null ? LocalDate.now() : date;
        try {
            database.transaction(connection -> {
                Visit visit = visits.lock(connection, visitId)
                        .orElseThrow(() -> new NotFoundException("Visit not found"));
                if (!visit.isOpen() || visit.isBilled()) {
                    throw new ValidationException("Only open, unbilled visits can be closed");
                }
                if (visit.isAdmitted()) {
                    throw new ValidationException("Admitted visits must be discharged, not closed directly");
                }
                if (visit.type() == VisitType.EMERGENCY) {
                    if (disposition == null || disposition == Disposition.ADMITTED) {
                        throw new ValidationException("Emergency close requires RELEASED, DIED, or REFERRED");
                    }
                    visits.setDisposition(connection, visitId, disposition);
                }
                billing.generate(connection, visitId, issuedOn);
                return null;
            });
        } catch (SQLException ex) {
            throw failure("Could not close visit", ex);
        }
    }

    /**
     * Finds a visit.
     *
     * @param visitId identifier
     * @return visit, if present
     */
    public Optional<Visit> find(int visitId) {
        try {
            return database.read(connection -> visits.find(connection, visitId));
        } catch (SQLException ex) {
            throw failure("Could not load visit", ex);
        }
    }

    /**
     * Lists a patient's visits.
     *
     * @param patientId patient identifier
     * @return visits
     */
    public List<Visit> byPatient(String patientId) {
        String id = required(patientId, "Patient");
        try {
            return database.read(connection -> visits.byPatient(connection, id));
        } catch (SQLException ex) {
            throw failure("Could not load visits", ex);
        }
    }

    /**
     * Lists open visits.
     *
     * @return open visits
     */
    public List<Visit> openVisits() {
        try {
            return database.read(visits::open);
        } catch (SQLException ex) {
            throw failure("Could not load open visits", ex);
        }
    }

    /**
     * Lists recent visits.
     *
     * @param limit maximum rows
     * @return recent visits
     */
    public List<Visit> recentVisits(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 200));
        try {
            return database.read(connection -> visits.recent(connection, safeLimit));
        } catch (SQLException ex) {
            throw failure("Could not load recent visits", ex);
        }
    }

    /**
     * Lists beds that are free for admission.
     *
     * @return free beds
     */
    public List<Bed> freeBeds() {
        try {
            return database.read(wards::freeBeds);
        } catch (SQLException ex) {
            throw failure("Could not load free beds", ex);
        }
    }

    private static String required(String value, String label) {
        if (value == null || value.trim().isEmpty()) {
            throw new ValidationException(label + " is required");
        }
        return value.trim();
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
