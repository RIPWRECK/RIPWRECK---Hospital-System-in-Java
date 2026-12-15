package hospital.model;

import java.time.LocalDate;

/** A radiographer. */
public final class Radiographer extends HealthcareWorker {

    /**
     * Creates a radiographer.
     *
     * @param staffId database identifier, or {@code 0}
     * @param firstName first name
     * @param lastName last name
     * @param dateOfBirth date of birth
     * @param gender gender
     * @param phone optional phone
     * @param licenceNumber unique licence number
     * @param hiredOn hire date
     */
    public Radiographer(int staffId, String firstName, String lastName, LocalDate dateOfBirth,
                        Gender gender, String phone, String licenceNumber, LocalDate hiredOn) {
        super(staffId, firstName, lastName, dateOfBirth, gender, phone, StaffType.RADIOGRAPHER,
                licenceNumber, hiredOn);
    }

    /** {@inheritDoc} */
    @Override
    public String roleDescription() {
        return "Radiographer";
    }
}
