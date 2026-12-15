package hospital.model;

import java.time.LocalDate;

/** Shared identity data for hospital staff. */
public abstract class HealthcareWorker extends Person {

    private final int staffId;
    private final StaffType staffType;
    private final String licenceNumber;
    private final LocalDate hiredOn;

    /**
     * Creates a staff member.
     *
     * @param staffId database identifier, or {@code 0} before insertion
     * @param firstName first name
     * @param lastName last name
     * @param dateOfBirth date of birth
     * @param gender gender
     * @param phone optional phone
     * @param staffType broad role
     * @param licenceNumber unique licence number
     * @param hiredOn hire date
     */
    protected HealthcareWorker(int staffId, String firstName, String lastName, LocalDate dateOfBirth,
                               Gender gender, String phone, StaffType staffType,
                               String licenceNumber, LocalDate hiredOn) {
        super(firstName, lastName, dateOfBirth, gender, phone);
        this.staffId = staffId;
        this.staffType = staffType;
        this.licenceNumber = licenceNumber;
        this.hiredOn = hiredOn;
    }

    /** @return staff identifier */
    public int staffId() {
        return staffId;
    }

    /** @return broad role */
    public StaffType staffType() {
        return staffType;
    }

    /** @return licence number */
    public String licenceNumber() {
        return licenceNumber;
    }

    /** @return hire date */
    public LocalDate hiredOn() {
        return hiredOn;
    }

    /** {@inheritDoc} */
    @Override
    public String identity() {
        return "S-" + staffId;
    }

    /** @return a short role label for screens */
    public abstract String roleDescription();
}
