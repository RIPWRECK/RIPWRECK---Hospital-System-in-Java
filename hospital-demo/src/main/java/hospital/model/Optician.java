package hospital.model;

import java.time.LocalDate;

/** An optician. */
public final class Optician extends Doctor {

    /**
     * Creates an optician.
     *
     * @param staffId database identifier, or {@code 0}
     * @param firstName first name
     * @param lastName last name
     * @param dateOfBirth date of birth
     * @param gender gender
     * @param phone optional phone
     * @param specialty optical specialty
     * @param licenceNumber unique licence number
     * @param hiredOn hire date
     */
    public Optician(int staffId, String firstName, String lastName, LocalDate dateOfBirth,
                    Gender gender, String phone, Specialty specialty,
                    String licenceNumber, LocalDate hiredOn) {
        super(staffId, firstName, lastName, dateOfBirth, gender, phone, DoctorType.OPTICIAN,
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
        return "Optician";
    }
}
