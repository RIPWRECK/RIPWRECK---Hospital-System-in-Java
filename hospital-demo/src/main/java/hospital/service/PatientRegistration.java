package hospital.service;

import hospital.model.Gender;
import hospital.model.PaymentMethod;

import java.time.LocalDate;

/**
 * Validated input for patient registration.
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
 * @param paymentMethod payment method
 *
 * @param insuranceNumber optional insurance number
 *
 * @param insuranceCompany optional insurance company
 */
public record PatientRegistration(String firstName, String lastName, LocalDate dateOfBirth,
                                  Gender gender, String phone, PaymentMethod paymentMethod,
                                  String insuranceNumber, String insuranceCompany) {
}
