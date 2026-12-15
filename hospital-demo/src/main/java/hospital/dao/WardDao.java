package hospital.dao;

import hospital.model.Bed;
import hospital.model.BedRate;
import hospital.model.ComfortTier;
import hospital.model.SeverityTier;
import hospital.model.Ward;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Ward, bed, and bed-rate persistence. */
public final class WardDao {

    private static final String SELECT_WARD = "SELECT w.ward_id, w.ward_name, w.comfort_tier, "
            + "w.severity_tier, w.beds_per_room, r.daily_rate "
            + "FROM ward w JOIN bed_rate r ON w.comfort_tier = r.comfort_tier "
            + "AND w.severity_tier = r.severity_tier ";

    private static final String SELECT_BED = "SELECT b.bed_id, b.ward_id, w.ward_name, w.comfort_tier, "
            + "w.severity_tier, r.daily_rate, b.bed_label, "
            + "NOT EXISTS (SELECT 1 FROM visit v WHERE v.bed_id = b.bed_id AND v.discharged_on IS NULL) "
            + "AS is_free FROM bed b JOIN ward w ON b.ward_id = w.ward_id "
            + "JOIN bed_rate r ON w.comfort_tier = r.comfort_tier "
            + "AND w.severity_tier = r.severity_tier ";

    private static final String FREE_BED = "NOT EXISTS (SELECT 1 FROM visit v WHERE v.bed_id = b.bed_id "
            + "AND v.discharged_on IS NULL) ";

    /**
     * Lists wards.
     *
     * @param connection connection
     * @return wards
     * @throws SQLException on database failure
     */
    public List<Ward> wards(Connection connection) throws SQLException {
        List<Ward> wards = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(SELECT_WARD + "ORDER BY w.ward_name");
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                wards.add(Rows.ward(rows));
            }
        }
        return wards;
    }

    /**
     * Finds a ward.
     *
     * @param connection connection
     * @param wardId identifier
     * @return ward, if present
     * @throws SQLException on database failure
     */
    public Optional<Ward> ward(Connection connection, int wardId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SELECT_WARD + "WHERE w.ward_id = ?")) {
            statement.setInt(1, wardId);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(Rows.ward(rows)) : Optional.empty();
            }
        }
    }

    /**
     * Finds the ward that owns a bed.
     *
     * @param connection connection
     * @param bedId bed identifier
     * @return ward, if present
     * @throws SQLException on database failure
     */
    public Optional<Ward> wardForBed(Connection connection, int bedId) throws SQLException {
        String sql = SELECT_WARD + "JOIN bed b ON b.ward_id = w.ward_id WHERE b.bed_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, bedId);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(Rows.ward(rows)) : Optional.empty();
            }
        }
    }

    /**
     * Lists all beds with free/occupied state.
     *
     * @param connection connection
     * @return beds
     * @throws SQLException on database failure
     */
    public List<Bed> beds(Connection connection) throws SQLException {
        List<Bed> beds = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                SELECT_BED + "ORDER BY w.ward_name, b.bed_label");
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                beds.add(Rows.bed(rows));
            }
        }
        return beds;
    }

    /**
     * Lists free beds.
     *
     * @param connection connection
     * @return free beds
     * @throws SQLException on database failure
     */
    public List<Bed> freeBeds(Connection connection) throws SQLException {
        List<Bed> beds = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                SELECT_BED + "WHERE " + FREE_BED + "ORDER BY w.ward_name, b.bed_label");
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                beds.add(Rows.bed(rows));
            }
        }
        return beds;
    }

    /**
     * Finds a bed.
     *
     * @param connection connection
     * @param bedId identifier
     * @return bed, if present
     * @throws SQLException on database failure
     */
    public Optional<Bed> bed(Connection connection, int bedId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SELECT_BED + "WHERE b.bed_id = ?")) {
            statement.setInt(1, bedId);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(Rows.bed(rows)) : Optional.empty();
            }
        }
    }

    /**
     * Locks a free bed for admission.
     *
     * @param connection connection
     * @param bedId identifier
     * @return the locked free bed, if present
     * @throws SQLException on database failure
     */
    public Optional<Bed> lockFreeBed(Connection connection, int bedId) throws SQLException {
        String sql = SELECT_BED + "WHERE b.bed_id = ? AND " + FREE_BED + "FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, bedId);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(Rows.bed(rows)) : Optional.empty();
            }
        }
    }

    /**
     * Lists the nine bed rates.
     *
     * @param connection connection
     * @return bed rates
     * @throws SQLException on database failure
     */
    public List<BedRate> rates(Connection connection) throws SQLException {
        List<BedRate> rates = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT * FROM bed_rate ORDER BY comfort_tier, severity_tier");
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                rates.add(Rows.bedRate(rows));
            }
        }
        return rates;
    }

    /**
     * Finds a bed rate.
     *
     * @param connection connection
     * @param comfort comfort tier
     * @param severity severity tier
     * @return rate, if present
     * @throws SQLException on database failure
     */
    public Optional<BedRate> rate(Connection connection, ComfortTier comfort, SeverityTier severity)
            throws SQLException {
        String sql = "SELECT * FROM bed_rate WHERE comfort_tier = ? AND severity_tier = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, comfort.name());
            statement.setString(2, severity.name());
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(Rows.bedRate(rows)) : Optional.empty();
            }
        }
    }

    /**
     * Inserts a ward.
     *
     * @param connection connection
     * @param name ward name
     * @param comfort comfort tier
     * @param severity severity tier
     * @param bedsPerRoom beds per room
     * @return generated identifier
     * @throws SQLException on database failure
     */
    public int insertWard(Connection connection, String name, ComfortTier comfort,
                          SeverityTier severity, int bedsPerRoom) throws SQLException {
        String sql = "INSERT INTO ward (ward_name, comfort_tier, severity_tier, beds_per_room) "
                + "VALUES (?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, name);
            statement.setString(2, comfort.name());
            statement.setString(3, severity.name());
            statement.setInt(4, bedsPerRoom);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("No generated ward id");
                }
                return keys.getInt(1);
            }
        }
    }

    /**
     * Updates a ward.
     *
     * @param connection connection
     * @param ward ward with updated values
     * @throws SQLException on database failure
     */
    public void updateWard(Connection connection, Ward ward) throws SQLException {
        String sql = "UPDATE ward SET ward_name = ?, comfort_tier = ?, severity_tier = ?, "
                + "beds_per_room = ? WHERE ward_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, ward.name());
            statement.setString(2, ward.comfortTier().name());
            statement.setString(3, ward.severityTier().name());
            statement.setInt(4, ward.bedsPerRoom());
            statement.setInt(5, ward.wardId());
            statement.executeUpdate();
        }
    }

    /**
     * Inserts a bed.
     *
     * @param connection connection
     * @param wardId ward identifier
     * @param label bed label
     * @return generated identifier
     * @throws SQLException on database failure
     */
    public int insertBed(Connection connection, int wardId, String label) throws SQLException {
        String sql = "INSERT INTO bed (ward_id, bed_label) VALUES (?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, wardId);
            statement.setString(2, label);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("No generated bed id");
                }
                return keys.getInt(1);
            }
        }
    }

    /**
     * Updates a bed.
     *
     * @param connection connection
     * @param bedId bed identifier
     * @param wardId ward identifier
     * @param label bed label
     * @throws SQLException on database failure
     */
    public void updateBed(Connection connection, int bedId, int wardId, String label) throws SQLException {
        String sql = "UPDATE bed SET ward_id = ?, bed_label = ? WHERE bed_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, wardId);
            statement.setString(2, label);
            statement.setInt(3, bedId);
            statement.executeUpdate();
        }
    }

    /**
     * Updates a bed rate.
     *
     * @param connection connection
     * @param comfort comfort tier
     * @param severity severity tier
     * @param dailyRate new rate
     * @throws SQLException on database failure
     */
    public void updateRate(Connection connection, ComfortTier comfort, SeverityTier severity,
                           BigDecimal dailyRate) throws SQLException {
        String sql = "UPDATE bed_rate SET daily_rate = ? WHERE comfort_tier = ? AND severity_tier = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setBigDecimal(1, dailyRate);
            statement.setString(2, comfort.name());
            statement.setString(3, severity.name());
            statement.executeUpdate();
        }
    }
}
