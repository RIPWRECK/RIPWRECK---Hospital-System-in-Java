package hospital.model;

import java.time.LocalDate;

/** A nurse. */
public final class Nurse extends HealthcareWorker {

    private final NurseUnit unit;

    /**
     * Creates a nurse.
     *
     * @param staffId database identifier, or {@code 0}
     * @param firstName first name
     * @param lastName last name
     * @param dateOfBirth date of birth
     * @param gender gender
     * @param phone optional phone
     * @param unit nursing unit
     * @param licenceNumber unique licence number
     * @param hiredOn hire date
     */
    public Nurse(int staffId, String firstName, String lastName, LocalDate dateOfBirth,
                 Gender gender, String phone, NurseUnit unit, String licenceNumber, LocalDate hiredOn) {
        super(staffId, firstName, lastName, dateOfBirth, gender, phone, StaffType.NURSE,
                licenceNumber, hiredOn);
        this.unit = unit;
    }

    /** @return nursing unit */
    public NurseUnit unit() {
        return unit;
    }

    /** {@inheritDoc} */
    @Override
    public String roleDescription() {
        return "Nurse (" + unit + ")";
    }
}
