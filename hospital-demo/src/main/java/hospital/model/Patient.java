package hospital.model;

import java.time.LocalDate;

/** A registered patient. */
public final class Patient extends Person implements Displayable {

    private final String patientId;
    private final LocalDate registeredOn;
    private final PaymentMethod paymentMethod;
    private final String insuranceNumber;
    private final String insuranceCompany;

    /**
     * Creates a patient.
     *
     * @param patientId identifier such as {@code P-0001}
     * @param firstName first name
     * @param lastName last name
     * @param dateOfBirth date of birth
     * @param gender gender
     * @param phone optional phone
     * @param registeredOn registration date
     * @param paymentMethod cash or insurance
     * @param insuranceNumber insurer membership number, or {@code null}
     * @param insuranceCompany insurer name, or {@code null}
     */
    public Patient(String patientId, String firstName, String lastName, LocalDate dateOfBirth,
                   Gender gender, String phone, LocalDate registeredOn, PaymentMethod paymentMethod,
                   String insuranceNumber, String insuranceCompany) {
        super(firstName, lastName, dateOfBirth, gender, phone);
        this.patientId = patientId;
        this.registeredOn = registeredOn;
        this.paymentMethod = paymentMethod;
        this.insuranceNumber = insuranceNumber;
        this.insuranceCompany = insuranceCompany;
    }

    /** @return patient identifier */
    public String patientId() {
        return patientId;
    }

    /** @return registration date */
    public LocalDate registeredOn() {
        return registeredOn;
    }

    /** @return cash or insurance */
    public PaymentMethod paymentMethod() {
        return paymentMethod;
    }

    /** @return optional insurer membership number */
    public String insuranceNumber() {
        return insuranceNumber;
    }

    /** @return optional insurer name */
    public String insuranceCompany() {
        return insuranceCompany;
    }

    /** @return {@code true} when the patient has insurance cover */
    public boolean isInsured() {
        return paymentMethod == PaymentMethod.INSURANCE;
    }

    /** {@inheritDoc} */
    @Override
    public String identity() {
        return patientId;
    }

    /** {@inheritDoc} */
    @Override
    public String displayInfo() {
        return patientId + " — " + fullName() + " (" + paymentMethod + ")";
    }
}
