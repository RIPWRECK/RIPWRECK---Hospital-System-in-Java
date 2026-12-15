package hospital.model;

import java.time.LocalDate;

/** A laboratory technician. */
public final class LabTechnician extends HealthcareWorker {

    /**
     * Creates a laboratory technician.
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
    public LabTechnician(int staffId, String firstName, String lastName, LocalDate dateOfBirth,
                         Gender gender, String phone, String licenceNumber, LocalDate hiredOn) {
        super(staffId, firstName, lastName, dateOfBirth, gender, phone, StaffType.LAB_TECHNICIAN,
                licenceNumber, hiredOn);
    }

    /** {@inheritDoc} */
    @Override
    public String roleDescription() {
        return "Lab technician";
    }
}
