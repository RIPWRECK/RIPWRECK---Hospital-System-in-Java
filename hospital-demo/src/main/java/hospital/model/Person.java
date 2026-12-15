package hospital.model;

import java.time.LocalDate;

/** Shared identity data for patients and staff. */
public abstract class Person {

    private final String firstName;
    private final String lastName;
    private final LocalDate dateOfBirth;
    private final Gender gender;
    private final String phone;

    /**
     * Creates a person.
     *
     * @param firstName first name
     * @param lastName last name
     * @param dateOfBirth date of birth
     * @param gender gender
     * @param phone optional phone number
     */
    protected Person(String firstName, String lastName, LocalDate dateOfBirth, Gender gender, String phone) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.dateOfBirth = dateOfBirth;
        this.gender = gender;
        this.phone = phone;
    }

    /** @return first name */
    public String firstName() {
        return firstName;
    }

    /** @return last name */
    public String lastName() {
        return lastName;
    }

    /** @return date of birth */
    public LocalDate dateOfBirth() {
        return dateOfBirth;
    }

    /** @return gender */
    public Gender gender() {
        return gender;
    }

    /** @return optional phone number */
    public String phone() {
        return phone;
    }

    /** @return first and last name */
    public String fullName() {
        return firstName + " " + lastName;
    }

    /** @return a short human-readable identity summary */
    public String getDetails() {
        return fullName() + " (" + gender + ", " + dateOfBirth + ")";
    }

    /** @return the database identity of this person */
    public abstract String identity();
}
