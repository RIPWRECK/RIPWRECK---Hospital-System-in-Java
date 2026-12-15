package hospital.dao;

import hospital.model.Doctor;
import hospital.model.HealthcareWorker;
import hospital.model.StaffType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Staff persistence. */
public final class StaffDao {

    private static final String SELECT = "SELECT s.staff_id, s.first_name, s.last_name, s.date_of_birth, "
            + "s.gender, s.phone, s.staff_type, s.doctor_type, s.specialty_id, "
            + "sp.name AS specialty_name, sp.consultation_fee, s.nurse_unit, s.licence_number, s.hired_on "
            + "FROM staff s LEFT JOIN specialty sp ON s.specialty_id = sp.specialty_id ";

    /**
     * Inserts a staff member.
     *
     * @param connection connection
     * @param staff staff member
     * @return generated identifier
     * @throws SQLException on database failure
     */
    public int insert(Connection connection, HealthcareWorker staff) throws SQLException {
        String sql = "INSERT INTO staff (first_name, last_name, date_of_birth, gender, phone, staff_type, "
                + "doctor_type, specialty_id, nurse_unit, licence_number, hired_on) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, staff.firstName());
            statement.setString(2, staff.lastName());
            statement.setDate(3, java.sql.Date.valueOf(staff.dateOfBirth()));
            statement.setString(4, staff.gender().name());
            statement.setString(5, staff.phone());
            statement.setString(6, staff.staffType().name());
            if (staff instanceof Doctor doctor) {
                statement.setString(7, doctor.doctorType().name());
                statement.setInt(8, doctor.specialty().specialtyId());
                statement.setNull(9, Types.VARCHAR);
            } else if (staff.staffType() == StaffType.NURSE
                    && staff instanceof hospital.model.Nurse nurse) {
                statement.setNull(7, Types.VARCHAR);
                statement.setNull(8, Types.INTEGER);
                statement.setString(9, nurse.unit().name());
            } else {
                statement.setNull(7, Types.VARCHAR);
                statement.setNull(8, Types.INTEGER);
                statement.setNull(9, Types.VARCHAR);
            }
            statement.setString(10, staff.licenceNumber());
            statement.setDate(11, java.sql.Date.valueOf(staff.hiredOn()));
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("No generated staff id");
                }
                return keys.getInt(1);
            }
        }
    }

    /**
     * Finds a staff member.
     *
     * @param connection connection
     * @param staffId identifier
     * @return staff member, if present
     * @throws SQLException on database failure
     */
    public Optional<HealthcareWorker> find(Connection connection, int staffId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SELECT + "WHERE s.staff_id = ?")) {
            statement.setInt(1, staffId);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(Rows.staff(rows)) : Optional.empty();
            }
        }
    }

    /**
     * Lists all staff.
     *
     * @param connection connection
     * @return staff
     * @throws SQLException on database failure
     */
    public List<HealthcareWorker> all(Connection connection) throws SQLException {
        List<HealthcareWorker> staff = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(SELECT + "ORDER BY s.staff_id");
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                staff.add(Rows.staff(rows));
            }
        }
        return staff;
    }

    /**
     * Lists doctors who can record consultations.
     *
     * @param connection connection
     * @return general and specialist doctors
     * @throws SQLException on database failure
     */
    public List<Doctor> consultingDoctors(Connection connection) throws SQLException {
        String sql = SELECT + "WHERE s.staff_type = 'DOCTOR' AND s.doctor_type IN ('GENERAL', 'SPECIALIST') "
                + "ORDER BY s.first_name, s.last_name";
        List<Doctor> doctors = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                doctors.add((Doctor) Rows.staff(rows));
            }
        }
        return doctors;
    }
}
