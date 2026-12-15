package hospital.model;

import java.time.LocalDate;

/** A specialist doctor. */
public final class Specialist extends Doctor {

    /**
     * Creates a specialist.
     *
     * @param staffId database identifier, or {@code 0}
     * @param firstName first name
     * @param lastName last name
     * @param dateOfBirth date of birth
     * @param gender gender
     * @param phone optional phone
     * @param specialty specialty
     * @param licenceNumber unique licence number
     * @param hiredOn hire date
     */
    public Specialist(int staffId, String firstName, String lastName, LocalDate dateOfBirth,
                      Gender gender, String phone, Specialty specialty,
                      String licenceNumber, LocalDate hiredOn) {
        super(staffId, firstName, lastName, dateOfBirth, gender, phone, DoctorType.SPECIALIST,
                specialty, licenceNumber, hiredOn);
    }

    /** {@inheritDoc} */
    @Override
    public String roleDescription() {
        return "Specialist — " + specialty().name();
    }
}
