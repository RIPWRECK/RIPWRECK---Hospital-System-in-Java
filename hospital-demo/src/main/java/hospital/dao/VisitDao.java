package hospital.dao;

import hospital.model.BillSummary;
import hospital.model.Consultation;
import hospital.model.Disposition;
import hospital.model.Patient;
import hospital.model.StaffAssignment;
import hospital.model.Visit;
import hospital.model.VisitType;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Visit, admission, clinical, and assignment persistence. */
public final class VisitDao {

    private static final String SELECT = "SELECT v.visit_id, v.visit_type, v.priority_level, "
            + "v.disposition, v.visit_date, v.reason, v.status, v.bed_id, b.bed_label, "
            + "v.admitted_on, v.discharged_on, v.complaint, v.diagnosis, v.treatment_notes, "
            + "v.discharge_summary, v.issued_on, v.subtotal, v.surcharge, v.insurance_covered, "
            + "v.total, p.patient_id, p.first_name, p.last_name, p.date_of_birth, p.gender, "
            + "p.phone, p.registered_on, p.payment_method, p.insurance_number, p.insurance_company "
            + "FROM visit v JOIN patient p ON v.patient_id = p.patient_id "
            + "LEFT JOIN bed b ON v.bed_id = b.bed_id ";

    /**
     * Inserts a visit.
     *
     * @param connection connection
     * @param visit visit
     * @return generated identifier
     * @throws SQLException on database failure
     */
    public int insert(Connection connection, Visit visit) throws SQLException {
        String sql = "INSERT INTO visit (patient_id, visit_type, priority_level, disposition, visit_date, "
                + "reason, status, bed_id, admitted_on, discharged_on, complaint, diagnosis, "
                + "treatment_notes, discharge_summary, issued_on, subtotal, surcharge, "
                + "insurance_covered, total) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, visit.patient().patientId());
            statement.setString(2, visit.type().name());
            setInteger(statement, 3, visit.priorityLevel());
            setEnum(statement, 4, visit.disposition());
            statement.setDate(5, java.sql.Date.valueOf(visit.visitDate()));
            statement.setString(6, visit.reason());
            statement.setString(7, visit.status().name());
            setInteger(statement, 8, visit.bedId());
            setDate(statement, 9, visit.admittedOn());
            setDate(statement, 10, visit.dischargedOn());
            statement.setString(11, visit.complaint());
            statement.setString(12, visit.diagnosis());
            statement.setString(13, visit.treatmentNotes());
            statement.setString(14, visit.dischargeSummary());
            setDate(statement, 15, visit.issuedOn());
            setDecimal(statement, 16, visit.subtotal());
            setDecimal(statement, 17, visit.surcharge());
            setDecimal(statement, 18, visit.insuranceCovered());
            setDecimal(statement, 19, visit.total());
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("No generated visit id");
                }
                return keys.getInt(1);
            }
        }
    }

    /**
     * Finds a visit.
     *
     * @param connection connection
     * @param visitId identifier
     * @return visit, if present
     * @throws SQLException on database failure
     */
    public Optional<Visit> find(Connection connection, int visitId) throws SQLException {
        return one(connection, SELECT + "WHERE v.visit_id = ?", visitId);
    }

    /**
     * Locks a visit row for a transaction.
     *
     * @param connection connection
     * @param visitId identifier
     * @return visit, if present
     * @throws SQLException on database failure
     */
    public Optional<Visit> lock(Connection connection, int visitId) throws SQLException {
        return one(connection, SELECT + "WHERE v.visit_id = ? FOR UPDATE", visitId);
    }

    /**
     * Lists a patient's visits.
     *
     * @param connection connection
     * @param patientId patient identifier
     * @return visits newest first
     * @throws SQLException on database failure
     */
    public List<Visit> byPatient(Connection connection, String patientId) throws SQLException {
        return many(connection, SELECT + "WHERE p.patient_id = ? ORDER BY v.visit_date DESC, v.visit_id DESC",
                statement -> statement.setString(1, patientId));
    }

    /**
     * Lists open visits.
     *
     * @param connection connection
     * @return open visits newest first
     * @throws SQLException on database failure
     */
    public List<Visit> open(Connection connection) throws SQLException {
        return many(connection, SELECT + "WHERE v.status = 'OPEN' ORDER BY v.visit_date DESC, v.visit_id DESC",
                statement -> { });
    }

    /**
     * Lists recent visits.
     *
     * @param connection connection
     * @param limit maximum rows
     * @return visits newest first
     * @throws SQLException on database failure
     */
    public List<Visit> recent(Connection connection, int limit) throws SQLException {
        return many(connection, SELECT + "ORDER BY v.visit_date DESC, v.visit_id DESC LIMIT ?",
                statement -> statement.setInt(1, limit));
    }

    /**
     * Assigns a staff member to a visit.
     *
     * @param connection connection
     * @param visitId visit identifier
     * @param staffId staff identifier
     * @param assignedOn assignment date
     * @throws SQLException on database failure
     */
    public void assign(Connection connection, int visitId, int staffId, LocalDate assignedOn)
            throws SQLException {
        String sql = "INSERT INTO staff_assignment (visit_id, staff_id, assigned_on) VALUES (?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, visitId);
            statement.setInt(2, staffId);
            statement.setDate(3, java.sql.Date.valueOf(assignedOn));
            statement.executeUpdate();
        }
    }

    /**
     * Lists a visit's staff assignments.
     *
     * @param connection connection
     * @param visitId visit identifier
     * @return assignments
     * @throws SQLException on database failure
     */
    public List<StaffAssignment> assignments(Connection connection, int visitId) throws SQLException {
        String sql = "SELECT a.assignment_id, a.visit_id, a.staff_id, "
                + "CONCAT(s.first_name, ' ', s.last_name) AS staff_name, s.staff_type, a.assigned_on "
                + "FROM staff_assignment a JOIN staff s ON a.staff_id = s.staff_id "
                + "WHERE a.visit_id = ? ORDER BY a.assigned_on, a.assignment_id";
        List<StaffAssignment> assignments = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, visitId);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    assignments.add(Rows.assignment(rows));
                }
            }
        }
        return assignments;
    }

    /**
     * Records a consultation.
     *
     * @param connection connection
     * @param visitId visit identifier
     * @param doctorId doctor identifier
     * @param consultedOn consultation date
     * @param feeCharged snapshotted fee
     * @throws SQLException on database failure
     */
    public void addConsultation(Connection connection, int visitId, int doctorId, LocalDate consultedOn,
                                BigDecimal feeCharged) throws SQLException {
        String sql = "INSERT INTO consultation (visit_id, doctor_id, consulted_on, fee_charged) "
                + "VALUES (?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, visitId);
            statement.setInt(2, doctorId);
            statement.setDate(3, java.sql.Date.valueOf(consultedOn));
            statement.setBigDecimal(4, feeCharged);
            statement.executeUpdate();
        }
    }

    /**
     * Lists a visit's consultations.
     *
     * @param connection connection
     * @param visitId visit identifier
     * @return consultations
     * @throws SQLException on database failure
     */
    public List<Consultation> consultations(Connection connection, int visitId) throws SQLException {
        String sql = "SELECT c.consultation_id, c.visit_id, c.doctor_id, "
                + "CONCAT(s.first_name, ' ', s.last_name) AS doctor_name, sp.name AS specialty_name, "
                + "c.consulted_on, c.fee_charged FROM consultation c "
                + "JOIN staff s ON c.doctor_id = s.staff_id JOIN specialty sp ON s.specialty_id = sp.specialty_id "
                + "WHERE c.visit_id = ? ORDER BY c.consulted_on, c.consultation_id";
        List<Consultation> consultations = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, visitId);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    consultations.add(Rows.consultation(rows));
                }
            }
        }
        return consultations;
    }

    /**
     * Updates the medical record fields.
     *
     * @param connection connection
     * @param visitId visit identifier
     * @param complaint complaint
     * @param diagnosis diagnosis
     * @param treatmentNotes treatment notes
     * @param dischargeSummary discharge summary
     * @throws SQLException on database failure
     */
    public void updateMedical(Connection connection, int visitId, String complaint, String diagnosis,
                              String treatmentNotes, String dischargeSummary) throws SQLException {
        String sql = "UPDATE visit SET complaint = ?, diagnosis = ?, treatment_notes = ?, "
                + "discharge_summary = ? WHERE visit_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, complaint);
            statement.setString(2, diagnosis);
            statement.setString(3, treatmentNotes);
            statement.setString(4, dischargeSummary);
            statement.setInt(5, visitId);
            statement.executeUpdate();
        }
    }

    /**
     * Marks a visit as admitted to a bed.
     *
     * @param connection connection
     * @param visitId visit identifier
     * @param bedId bed identifier
     * @param admittedOn admission date
     * @param visitType resulting visit type
     * @param disposition resulting disposition
     * @throws SQLException on database failure
     */
    public void admit(Connection connection, int visitId, int bedId, LocalDate admittedOn,
                      VisitType visitType, Disposition disposition) throws SQLException {
        String sql = "UPDATE visit SET bed_id = ?, admitted_on = ?, visit_type = ?, disposition = ? "
                + "WHERE visit_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, bedId);
            statement.setDate(2, java.sql.Date.valueOf(admittedOn));
            statement.setString(3, visitType.name());
            setEnum(statement, 4, disposition);
            statement.setInt(5, visitId);
            statement.executeUpdate();
        }
    }

    /**
     * Marks an admitted visit as discharged.
     *
     * @param connection connection
     * @param visitId visit identifier
     * @param dischargedOn discharge date
     * @param visitType resulting visit type
     * @param disposition resulting disposition
     * @throws SQLException on database failure
     */
    public void discharge(Connection connection, int visitId, LocalDate dischargedOn,
                          VisitType visitType, Disposition disposition) throws SQLException {
        String sql = "UPDATE visit SET discharged_on = ?, visit_type = ?, disposition = ? WHERE visit_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setDate(1, java.sql.Date.valueOf(dischargedOn));
            statement.setString(2, visitType.name());
            setEnum(statement, 3, disposition);
            statement.setInt(4, visitId);
            statement.executeUpdate();
        }
    }

    /**
     * Sets an emergency disposition.
     *
     * @param connection connection
     * @param visitId visit identifier
     * @param disposition disposition
     * @throws SQLException on database failure
     */
    public void setDisposition(Connection connection, int visitId, Disposition disposition)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE visit SET disposition = ? WHERE visit_id = ?")) {
            setEnum(statement, 1, disposition);
            statement.setInt(2, visitId);
            statement.executeUpdate();
        }
    }

    /**
     * Updates insurance coverage.
     *
     * @param connection connection
     * @param visitId visit identifier
     * @param insuranceCovered insurer share
     * @throws SQLException on database failure
     */
    public void setCoverage(Connection connection, int visitId, BigDecimal insuranceCovered)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE visit SET insurance_covered = ? WHERE visit_id = ?")) {
            statement.setBigDecimal(1, insuranceCovered);
            statement.setInt(2, visitId);
            statement.executeUpdate();
        }
    }

    /**
     * Closes a visit and stores its bill totals.
     *
     * @param connection connection
     * @param visitId visit identifier
     * @param issuedOn issue date
     * @param summary generated bill
     * @throws SQLException on database failure
     */
    public void close(Connection connection, int visitId, LocalDate issuedOn, BillSummary summary)
            throws SQLException {
        String sql = "UPDATE visit SET status = 'CLOSED', issued_on = ?, subtotal = ?, surcharge = ?, "
                + "insurance_covered = ?, total = ? WHERE visit_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setDate(1, java.sql.Date.valueOf(issuedOn));
            statement.setBigDecimal(2, summary.subtotal());
            statement.setBigDecimal(3, summary.surcharge());
            statement.setBigDecimal(4, summary.insuranceCovered());
            statement.setBigDecimal(5, summary.total());
            statement.setInt(6, visitId);
            statement.executeUpdate();
        }
    }

    private Optional<Visit> one(Connection connection, String sql, int visitId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, visitId);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(map(rows)) : Optional.empty();
            }
        }
    }

    private List<Visit> many(Connection connection, String sql, StatementBinder binder)
            throws SQLException {
        List<Visit> visits = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            binder.bind(statement);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    visits.add(map(rows));
                }
            }
        }
        return visits;
    }

    private Visit map(ResultSet rows) throws SQLException {
        Patient patient = Rows.patient(rows);
        return Rows.visit(rows, patient);
    }

    private static void setDate(PreparedStatement statement, int index, LocalDate value)
            throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.DATE);
        } else {
            statement.setDate(index, java.sql.Date.valueOf(value));
        }
    }

    private static void setDecimal(PreparedStatement statement, int index, BigDecimal value)
            throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.DECIMAL);
        } else {
            statement.setBigDecimal(index, value);
        }
    }

    private static void setInteger(PreparedStatement statement, int index, Integer value)
            throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.INTEGER);
        } else {
            statement.setInt(index, value);
        }
    }

    private static void setEnum(PreparedStatement statement, int index, Enum<?> value)
            throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.VARCHAR);
        } else {
            statement.setString(index, value.name());
        }
    }

    @FunctionalInterface
    private interface StatementBinder {
        void bind(PreparedStatement statement) throws SQLException;
    }
}
