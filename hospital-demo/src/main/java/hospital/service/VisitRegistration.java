package hospital.service;

import hospital.model.VisitType;

import java.time.LocalDate;

/**
 * Validated input for opening a visit.
 *
 * @param patientId patient identifier
 *
 * @param visitType visit type
 *
 * @param reason optional reason
 *
 * @param priorityLevel emergency priority from 1 to 5, otherwise null
 *
 * @param visitDate visit date
 */
public record VisitRegistration(String patientId, VisitType visitType, String reason,
                                Integer priorityLevel, LocalDate visitDate) {
}
