package hospital.dao;

import hospital.model.Patient;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Patient persistence. */
public final class PatientDao {

    /**
     * Generates the next patient identifier.
     *
     * @param connection connection
     * @return identifier such as {@code P-0007}
     * @throws SQLException on database failure
     */
    public String nextId(Connection connection) throws SQLException {
        String sql = "SELECT COALESCE(MAX(CAST(SUBSTRING(patient_id, 3) AS UNSIGNED)), 0) "
                + "FROM patient";
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rows = statement.executeQuery()) {
            rows.next();
            long number = rows.getLong(1);
            return String.format("P-%04d", number + 1);
        }
    }

    /**
     * Inserts a patient.
     *
     * @param connection connection
     * @param patient patient
     * @throws SQLException on database failure
     */
    public void insert(Connection connection, Patient patient) throws SQLException {
        String sql = "INSERT INTO patient (patient_id, first_name, last_name, date_of_birth, gender, "
                + "phone, registered_on, payment_method, insurance_number, insurance_company) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, patient.patientId());
            statement.setString(2, patient.firstName());
            statement.setString(3, patient.lastName());
            statement.setDate(4, java.sql.Date.valueOf(patient.dateOfBirth()));
            statement.setString(5, patient.gender().name());
            statement.setString(6, patient.phone());
            statement.setDate(7, java.sql.Date.valueOf(patient.registeredOn()));
            statement.setString(8, patient.paymentMethod().name());
            statement.setString(9, patient.insuranceNumber());
            statement.setString(10, patient.insuranceCompany());
            statement.executeUpdate();
        }
    }

    /**
     * Finds a patient.
     *
     * @param connection connection
     * @param patientId identifier
     * @return patient, if present
     * @throws SQLException on database failure
     */
    public Optional<Patient> find(Connection connection, String patientId) throws SQLException {
        String sql = "SELECT * FROM patient WHERE patient_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, patientId);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(Rows.patient(rows)) : Optional.empty();
            }
        }
    }

    /**
     * Searches patients by identifier, name, or phone.
     *
     * @param connection connection
     * @param query search text
     * @return matching patients
     * @throws SQLException on database failure
     */
    public List<Patient> search(Connection connection, String query) throws SQLException {
        String sql = "SELECT * FROM patient WHERE patient_id LIKE ? OR first_name LIKE ? "
                + "OR last_name LIKE ? OR phone LIKE ? ORDER BY patient_id LIMIT 50";
        String like = "%" + query + "%";
        List<Patient> patients = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, like);
            statement.setString(2, like);
            statement.setString(3, like);
            statement.setString(4, like);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    patients.add(Rows.patient(rows));
                }
            }
        }
        return patients;
    }

    /**
     * Lists recent patients.
     *
     * @param connection connection
     * @param limit maximum rows
     * @return recent patients
     * @throws SQLException on database failure
     */
    public List<Patient> recent(Connection connection, int limit) throws SQLException {
        String sql = "SELECT * FROM patient ORDER BY registered_on DESC, patient_id DESC LIMIT ?";
        List<Patient> patients = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, limit);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    patients.add(Rows.patient(rows));
                }
            }
        }
        return patients;
    }
}
