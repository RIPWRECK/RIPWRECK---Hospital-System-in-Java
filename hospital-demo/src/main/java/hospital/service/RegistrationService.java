package hospital.service;

import hospital.dao.CatalogueDao;
import hospital.dao.PatientDao;
import hospital.dao.StaffDao;
import hospital.db.Database;
import hospital.error.AppException;
import hospital.error.ValidationException;
import hospital.model.Dentist;
import hospital.model.Doctor;
import hospital.model.DoctorType;
import hospital.model.GeneralDoctor;
import hospital.model.HealthcareWorker;
import hospital.model.LabTechnician;
import hospital.model.Nurse;
import hospital.model.Optician;
import hospital.model.Patient;
import hospital.model.PaymentMethod;
import hospital.model.Radiographer;
import hospital.model.Specialist;
import hospital.model.Specialty;
import hospital.model.StaffType;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Patient and staff registration. */
public final class RegistrationService {

    private final Database database;
    private final PatientDao patients;
    private final StaffDao staff;
    private final CatalogueDao catalogue;

    /**
     * Creates a registration service.
     *
     * @param database database
     * @param patients patient DAO
     * @param staff staff DAO
     * @param catalogue catalogue DAO
     */
    public RegistrationService(Database database, PatientDao patients, StaffDao staff,
                               CatalogueDao catalogue) {
        this.database = database;
        this.patients = patients;
        this.staff = staff;
        this.catalogue = catalogue;
    }

    /**
     * Registers a patient. The identifier is generated and the row inserted in one serialized
     * transaction. Insurance details are required for insurance patients and rejected for cash
     * patients.
     *
     * @param registration validated form input
     * @return the created patient
     */
    public Patient registerPatient(PatientRegistration registration) {
        String first = text(registration.firstName(), "First name");
        String last = text(registration.lastName(), "Last name");
        if (registration.dateOfBirth() == null) {
            throw new ValidationException("Date of birth is required");
        }
        if (registration.dateOfBirth().isAfter(LocalDate.now())) {
            throw new ValidationException("Date of birth cannot be in the future");
        }
        if (registration.gender() == null) {
            throw new ValidationException("Gender is required");
        }
        if (registration.paymentMethod() == null) {
            throw new ValidationException("Payment method is required");
        }
        String insuranceNumber = optional(registration.insuranceNumber());
        String insuranceCompany = optional(registration.insuranceCompany());
        if (registration.paymentMethod() == PaymentMethod.INSURANCE) {
            if (insuranceNumber == null || insuranceCompany == null) {
                throw new ValidationException("Insurance number and company are required for insured patients");
            }
        } else {
            if (insuranceNumber != null || insuranceCompany != null) {
                throw new ValidationException("Cash patients must not have insurance details");
            }
        }
        String phone = optional(registration.phone());
        try {
            return database.transaction(connection -> {
                String patientId = patients.nextId(connection);
                Patient patient = new Patient(patientId, first, last, registration.dateOfBirth(),
                        registration.gender(), phone, LocalDate.now(), registration.paymentMethod(),
                        insuranceNumber, insuranceCompany);
                patients.insert(connection, patient);
                return patient;
            });
        } catch (SQLException ex) {
            throw failure("Could not register patient", ex);
        }
    }

    /**
     * Registers a doctor, nurse, laboratory technician, or radiographer. Role fields are validated
     * against the staff type and the licence must be unique.
     *
     * @param registration validated form input
     * @return the created staff member
     */
    public HealthcareWorker registerStaff(StaffRegistration registration) {
        String first = text(registration.firstName(), "First name");
        String last = text(registration.lastName(), "Last name");
        if (registration.dateOfBirth() == null) {
            throw new ValidationException("Date of birth is required");
        }
        if (registration.dateOfBirth().isAfter(LocalDate.now())) {
            throw new ValidationException("Date of birth cannot be in the future");
        }
        if (registration.gender() == null) {
            throw new ValidationException("Gender is required");
        }
        if (registration.staffType() == null) {
            throw new ValidationException("Staff type is required");
        }
        if (registration.hiredOn() == null) {
            throw new ValidationException("Hire date is required");
        }
        String licence = text(registration.licenceNumber(), "Licence number");
        String phone = optional(registration.phone());
        StaffType type = registration.staffType();
        DoctorType doctorType = registration.doctorType();
        Integer specialtyId = registration.specialtyId();
        if (type == StaffType.DOCTOR) {
            if (doctorType == null || specialtyId == null) {
                throw new ValidationException("Doctors require a doctor type and specialty");
            }
            if (registration.nurseUnit() != null) {
                throw new ValidationException("Doctors cannot have a nursing unit");
            }
        } else if (type == StaffType.NURSE) {
            if (registration.nurseUnit() == null) {
                throw new ValidationException("Nurses require a unit");
            }
            if (doctorType != null || specialtyId != null) {
                throw new ValidationException("Nurses cannot have a doctor type or specialty");
            }
        } else if (doctorType != null || specialtyId != null || registration.nurseUnit() != null) {
            throw new ValidationException("This staff type cannot have a doctor type, specialty, or nursing unit");
        }

        try {
            return database.transaction(connection -> {
                Specialty specialty = null;
                if (specialtyId != null) {
                    specialty = catalogue.specialty(connection, specialtyId)
                            .orElseThrow(() -> new ValidationException("Specialty not found"));
                }
                HealthcareWorker worker = switch (type) {
                    case DOCTOR -> doctor(doctorType, 0, first, last, registration, phone, specialty, licence);
                    case NURSE -> new Nurse(0, first, last, registration.dateOfBirth(),
                            registration.gender(), phone, registration.nurseUnit(), licence,
                            registration.hiredOn());
                    case LAB_TECHNICIAN -> new LabTechnician(0, first, last, registration.dateOfBirth(),
                            registration.gender(), phone, licence, registration.hiredOn());
                    case RADIOGRAPHER -> new Radiographer(0, first, last, registration.dateOfBirth(),
                            registration.gender(), phone, licence, registration.hiredOn());
                };
                int staffId = staff.insert(connection, worker);
                return staff.find(connection, staffId)
                        .orElseThrow(() -> new AppException("Staff was inserted but could not be read"));
            });
        } catch (SQLException ex) {
            throw failure("Could not register staff member; the licence may already exist", ex);
        }
    }

    /**
     * Searches patients by identifier, name, or phone.
     *
     * @param query search text
     * @return matches
     */
    public List<Patient> searchPatients(String query) {
        String trimmed = optional(query);
        try {
            return database.read(connection -> trimmed == null
                    ? patients.recent(connection, 50)
                    : patients.search(connection, trimmed));
        } catch (SQLException ex) {
            throw failure("Could not search patients", ex);
        }
    }

    /**
     * Lists recent patients.
     *
     * @param limit maximum rows
     * @return recent patients
     */
    public List<Patient> recentPatients(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 200));
        try {
            return database.read(connection -> patients.recent(connection, safeLimit));
        } catch (SQLException ex) {
            throw failure("Could not load recent patients", ex);
        }
    }

    /**
     * Finds a patient.
     *
     * @param patientId identifier
     * @return patient, if present
     */
    public Optional<Patient> findPatient(String patientId) {
        String id = text(patientId, "Patient");
        try {
            return database.read(connection -> patients.find(connection, id));
        } catch (SQLException ex) {
            throw failure("Could not load patient", ex);
        }
    }

    /**
     * Lists specialties for registration forms.
     *
     * @return specialties
     */
    public List<Specialty> specialties() {
        try {
            return database.read(catalogue::specialties);
        } catch (SQLException ex) {
            throw failure("Could not load specialties", ex);
        }
    }

    private Doctor doctor(DoctorType type, int staffId, String first, String last,
                          StaffRegistration registration, String phone, Specialty specialty,
                          String licence) {
        if (specialty == null) {
            throw new ValidationException("Doctors require a specialty");
        }
        return switch (type) {
            case GENERAL -> new GeneralDoctor(staffId, first, last, registration.dateOfBirth(),
                    registration.gender(), phone, specialty, licence, registration.hiredOn());
            case SPECIALIST -> new Specialist(staffId, first, last, registration.dateOfBirth(),
                    registration.gender(), phone, specialty, licence, registration.hiredOn());
            case DENTIST -> new Dentist(staffId, first, last, registration.dateOfBirth(),
                    registration.gender(), phone, specialty, licence, registration.hiredOn());
            case OPTICIAN -> new Optician(staffId, first, last, registration.dateOfBirth(),
                    registration.gender(), phone, specialty, licence, registration.hiredOn());
        };
    }

    private static String text(String value, String label) {
        if (value == null || value.trim().isEmpty()) {
            throw new ValidationException(label + " is required");
        }
        return value.trim();
    }

    private static String optional(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        return value.trim();
    }

    private static AppException failure(String message, SQLException ex) {
        if (ex.getErrorCode() == 1062) {
            return new ValidationException("A record with the same unique value already exists");
        }
        return new AppException(500, message, ex);
    }
}
