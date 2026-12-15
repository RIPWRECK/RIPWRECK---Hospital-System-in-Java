package hospital.dao;

import hospital.error.NotFoundException;
import hospital.model.Drug;
import hospital.model.Service;
import hospital.model.Specialty;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Drug, service, specialty, and billing-setting persistence. */
public final class CatalogueDao {

    /**
     * Lists drugs.
     *
     * @param connection connection
     * @return drugs alphabetically
     * @throws SQLException on database failure
     */
    public List<Drug> drugs(Connection connection) throws SQLException {
        List<Drug> drugs = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM drug ORDER BY name");
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                drugs.add(Rows.drug(rows));
            }
        }
        return drugs;
    }

    /**
     * Finds a drug.
     *
     * @param connection connection
     * @param drugId identifier
     * @return drug, if present
     * @throws SQLException on database failure
     */
    public Optional<Drug> drug(Connection connection, int drugId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM drug WHERE drug_id = ?")) {
            statement.setInt(1, drugId);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(Rows.drug(rows)) : Optional.empty();
            }
        }
    }

    /**
     * Locks a drug row for dispensing.
     *
     * @param connection connection
     * @param drugId identifier
     * @return drug, if present
     * @throws SQLException on database failure
     */
    public Optional<Drug> lockDrug(Connection connection, int drugId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT * FROM drug WHERE drug_id = ? FOR UPDATE")) {
            statement.setInt(1, drugId);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(Rows.drug(rows)) : Optional.empty();
            }
        }
    }

    /**
     * Inserts a drug.
     *
     * @param connection connection
     * @param drug drug values
     * @return generated identifier
     * @throws SQLException on database failure
     */
    public int insertDrug(Connection connection, Drug drug) throws SQLException {
        String sql = "INSERT INTO drug (name, unit, unit_price, stock_quantity) VALUES (?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, drug.name());
            statement.setString(2, drug.unit());
            statement.setBigDecimal(3, drug.unitPrice());
            statement.setInt(4, drug.stockQuantity());
            statement.executeUpdate();
            return key(statement, "drug");
        }
    }

    /**
     * Updates a drug.
     *
     * @param connection connection
     * @param drug drug with updated values
     * @throws SQLException on database failure
     */
    public void updateDrug(Connection connection, Drug drug) throws SQLException {
        String sql = "UPDATE drug SET name = ?, unit = ?, unit_price = ?, stock_quantity = ? WHERE drug_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, drug.name());
            statement.setString(2, drug.unit());
            statement.setBigDecimal(3, drug.unitPrice());
            statement.setInt(4, drug.stockQuantity());
            statement.setInt(5, drug.drugId());
            statement.executeUpdate();
        }
    }

    /**
     * Decrements stock when enough is available.
     *
     * @param connection connection
     * @param drugId drug identifier
     * @param quantity quantity to remove
     * @return {@code true} when stock was decremented
     * @throws SQLException on database failure
     */
    public boolean decrementStock(Connection connection, int drugId, int quantity) throws SQLException {
        String sql = "UPDATE drug SET stock_quantity = stock_quantity - ? "
                + "WHERE drug_id = ? AND stock_quantity >= ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, quantity);
            statement.setInt(2, drugId);
            statement.setInt(3, quantity);
            return statement.executeUpdate() == 1;
        }
    }

    /**
     * Lists services.
     *
     * @param connection connection
     * @return services ordered by category and name
     * @throws SQLException on database failure
     */
    public List<Service> services(Connection connection) throws SQLException {
        List<Service> services = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT * FROM service ORDER BY category, name");
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                services.add(Rows.service(rows));
            }
        }
        return services;
    }

    /**
     * Finds a service.
     *
     * @param connection connection
     * @param serviceId identifier
     * @return service, if present
     * @throws SQLException on database failure
     */
    public Optional<Service> service(Connection connection, int serviceId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT * FROM service WHERE service_id = ?")) {
            statement.setInt(1, serviceId);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(Rows.service(rows)) : Optional.empty();
            }
        }
    }

    /**
     * Inserts a service.
     *
     * @param connection connection
     * @param service service values
     * @return generated identifier
     * @throws SQLException on database failure
     */
    public int insertService(Connection connection, Service service) throws SQLException {
        String sql = "INSERT INTO service (code, name, category, sub_category, price) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, service.code());
            statement.setString(2, service.name());
            statement.setString(3, service.category().name());
            statement.setString(4, service.subCategory());
            statement.setBigDecimal(5, service.price());
            statement.executeUpdate();
            return key(statement, "service");
        }
    }

    /**
     * Updates a service.
     *
     * @param connection connection
     * @param service service with updated values
     * @throws SQLException on database failure
     */
    public void updateService(Connection connection, Service service) throws SQLException {
        String sql = "UPDATE service SET code = ?, name = ?, category = ?, sub_category = ?, price = ? "
                + "WHERE service_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, service.code());
            statement.setString(2, service.name());
            statement.setString(3, service.category().name());
            statement.setString(4, service.subCategory());
            statement.setBigDecimal(5, service.price());
            statement.setInt(6, service.serviceId());
            statement.executeUpdate();
        }
    }

    /**
     * Lists specialties.
     *
     * @param connection connection
     * @return specialties alphabetically
     * @throws SQLException on database failure
     */
    public List<Specialty> specialties(Connection connection) throws SQLException {
        List<Specialty> specialties = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT * FROM specialty ORDER BY name");
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                specialties.add(Rows.specialty(rows));
            }
        }
        return specialties;
    }

    /**
     * Finds a specialty.
     *
     * @param connection connection
     * @param specialtyId identifier
     * @return specialty, if present
     * @throws SQLException on database failure
     */
    public Optional<Specialty> specialty(Connection connection, int specialtyId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT * FROM specialty WHERE specialty_id = ?")) {
            statement.setInt(1, specialtyId);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(Rows.specialty(rows)) : Optional.empty();
            }
        }
    }

    /**
     * Inserts a specialty.
     *
     * @param connection connection
     * @param name name
     * @param consultationFee fee
     * @return generated identifier
     * @throws SQLException on database failure
     */
    public int insertSpecialty(Connection connection, String name, BigDecimal consultationFee)
            throws SQLException {
        String sql = "INSERT INTO specialty (name, consultation_fee) VALUES (?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, name);
            statement.setBigDecimal(2, consultationFee);
            statement.executeUpdate();
            return key(statement, "specialty");
        }
    }

    /**
     * Updates a specialty.
     *
     * @param connection connection
     * @param specialty specialty with updated values
     * @throws SQLException on database failure
     */
    public void updateSpecialty(Connection connection, Specialty specialty) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE specialty SET name = ?, consultation_fee = ? WHERE specialty_id = ?")) {
            statement.setString(1, specialty.name());
            statement.setBigDecimal(2, specialty.consultationFee());
            statement.setInt(3, specialty.specialtyId());
            statement.executeUpdate();
        }
    }

    /**
     * Lists billing settings.
     *
     * @param connection connection
     * @return setting key/value pairs
     * @throws SQLException on database failure
     */
    public Map<String, String> settings(Connection connection) throws SQLException {
        Map<String, String> settings = new LinkedHashMap<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT setting_key, setting_value FROM billing_setting ORDER BY setting_key");
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                settings.put(rows.getString("setting_key"), rows.getString("setting_value"));
            }
        }
        return settings;
    }

    /**
     * Reads a setting.
     *
     * @param connection connection
     * @param key setting key
     * @return setting value
     * @throws SQLException on database failure
     * @throws NotFoundException when the setting is missing
     */
    public String setting(Connection connection, String key) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT setting_value FROM billing_setting WHERE setting_key = ?")) {
            statement.setString(1, key);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) {
                    throw new NotFoundException("Setting not found: " + key);
                }
                return rows.getString(1);
            }
        }
    }

    /**
     * Reads a decimal setting.
     *
     * @param connection connection
     * @param key setting key
     * @return decimal value
     * @throws SQLException on database failure
     */
    public BigDecimal decimalSetting(Connection connection, String key) throws SQLException {
        String value = setting(connection, key);
        try {
            return new BigDecimal(value);
        } catch (NumberFormatException ex) {
            throw new NotFoundException("Setting " + key + " is not a number");
        }
    }

    /**
     * Updates a setting.
     *
     * @param connection connection
     * @param key setting key
     * @param value new value
     * @throws SQLException on database failure
     */
    public void updateSetting(Connection connection, String key, String value) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE billing_setting SET setting_value = ? WHERE setting_key = ?")) {
            statement.setString(1, value);
            statement.setString(2, key);
            if (statement.executeUpdate() != 1) {
                throw new NotFoundException("Setting not found: " + key);
            }
        }
    }

    private int key(PreparedStatement statement, String entity) throws SQLException {
        try (ResultSet keys = statement.getGeneratedKeys()) {
            if (!keys.next()) {
                throw new SQLException("No generated " + entity + " id");
            }
            return keys.getInt(1);
        }
    }
}
