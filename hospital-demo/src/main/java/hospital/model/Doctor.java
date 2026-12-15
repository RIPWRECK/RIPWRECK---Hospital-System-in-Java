package hospital.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A doctor, with a specialty and a consultation fee. */
public abstract class Doctor extends HealthcareWorker {

    private final DoctorType doctorType;
    private final Specialty specialty;

    /**
     * Creates a doctor.
     *
     * @param staffId database identifier, or {@code 0} before insertion
     * @param firstName first name
     * @param lastName last name
     * @param dateOfBirth date of birth
     * @param gender gender
     * @param phone optional phone
     * @param doctorType doctor subtype
     * @param specialty doctor specialty
     * @param licenceNumber unique licence number
     * @param hiredOn hire date
     */
    protected Doctor(int staffId, String firstName, String lastName, LocalDate dateOfBirth,
                     Gender gender, String phone, DoctorType doctorType, Specialty specialty,
                     String licenceNumber, LocalDate hiredOn) {
        super(staffId, firstName, lastName, dateOfBirth, gender, phone, StaffType.DOCTOR,
                licenceNumber, hiredOn);
        this.doctorType = doctorType;
        this.specialty = specialty;
    }

    /** @return doctor subtype */
    public DoctorType doctorType() {
        return doctorType;
    }

    /** @return specialty */
    public Specialty specialty() {
        return specialty;
    }

    /** @return the specialty consultation fee */
    public BigDecimal consultationFee() {
        return specialty.consultationFee();
    }

    /** @return {@code true} when this doctor can record consultations */
    public boolean performsConsultations() {
        return true;
    }

    /** {@inheritDoc} */
    @Override
    public String roleDescription() {
        return doctorType + " — " + specialty.name();
    }
}
