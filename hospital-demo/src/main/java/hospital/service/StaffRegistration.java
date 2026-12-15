package hospital.service;

import hospital.model.DoctorType;
import hospital.model.Gender;
import hospital.model.NurseUnit;
import hospital.model.StaffType;

import java.time.LocalDate;

/**
 * Validated input for staff registration.
 *
 * @param firstName first name
 *
 * @param lastName last name
 *
 * @param dateOfBirth date of birth
 *
 * @param gender gender
 *
 * @param phone optional phone
 *
 * @param staffType staff type
 *
 * @param doctorType doctor type for doctors, otherwise null
 *
 * @param specialtyId specialty identifier for doctors, otherwise null
 *
 * @param nurseUnit nursing unit for nurses, otherwise null
 *
 * @param licenceNumber unique licence number
 *
 * @param hiredOn hire date
 */
public record StaffRegistration(String firstName, String lastName, LocalDate dateOfBirth,
                                Gender gender, String phone, StaffType staffType,
                                DoctorType doctorType, Integer specialtyId, NurseUnit nurseUnit,
                                String licenceNumber, LocalDate hiredOn) {
}
