package hospital.model;

import java.time.LocalDate;

/**
 * A staff member assigned to a visit.
 *
 * @param assignmentId assignment identifier
 *
 * @param visitId visit identifier
 *
 * @param staffId staff identifier
 *
 * @param staffName read-model staff name
 *
 * @param staffType staff type
 *
 * @param assignedOn assignment date
 */
public record StaffAssignment(int assignmentId, int visitId, int staffId, String staffName,
                              StaffType staffType, LocalDate assignedOn) {
}
