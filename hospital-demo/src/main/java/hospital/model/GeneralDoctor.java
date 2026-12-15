package hospital.model;

import java.time.LocalDate;

/** A general-practice doctor. */
public final class GeneralDoctor extends Doctor {

    /**
     * Creates a general doctor.
     *
     * @param staffId database identifier, or {@code 0}
     * @param firstName first name
     * @param lastName last name
     * @param dateOfBirth date of birth
     * @param gender gender
     * @param phone optional phone
     * @param specialty general-medicine specialty
     * @param licenceNumber unique licence number
     * @param hiredOn hire date
     */
    public GeneralDoctor(int staffId, String firstName, String lastName, LocalDate dateOfBirth,
                         Gender gender, String phone, Specialty specialty,
                         String licenceNumber, LocalDate hiredOn) {
        super(staffId, firstName, lastName, dateOfBirth, gender, phone, DoctorType.GENERAL,
                specialty, licenceNumber, hiredOn);
    }

    /** {@inheritDoc} */
    @Override
    public String roleDescription() {
        return "General doctor";
    }
}
