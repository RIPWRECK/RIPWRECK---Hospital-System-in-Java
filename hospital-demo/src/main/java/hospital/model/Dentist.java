package hospital.model;

import java.time.LocalDate;

/** A dentist. */
public final class Dentist extends Doctor {

    /**
     * Creates a dentist.
     *
     * @param staffId database identifier, or {@code 0}
     * @param firstName first name
     * @param lastName last name
     * @param dateOfBirth date of birth
     * @param gender gender
     * @param phone optional phone
     * @param specialty dentistry specialty
     * @param licenceNumber unique licence number
     * @param hiredOn hire date
     */
    public Dentist(int staffId, String firstName, String lastName, LocalDate dateOfBirth,
                   Gender gender, String phone, Specialty specialty,
                   String licenceNumber, LocalDate hiredOn) {
        super(staffId, firstName, lastName, dateOfBirth, gender, phone, DoctorType.DENTIST,
                specialty, licenceNumber, hiredOn);
    }

    /** {@inheritDoc} */
    @Override
    public boolean performsConsultations() {
        return false;
    }

    /** {@inheritDoc} */
    @Override
    public String roleDescription() {
        return "Dentist";
    }
}
