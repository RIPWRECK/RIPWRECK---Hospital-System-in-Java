package hospital.dao;

import hospital.model.VisitDrug;
import hospital.model.VisitService;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Visit drug and visit service persistence. */
public final class ChargeDao {

    /**
     * Inserts a dispensed drug.
     *
     * @param connection connection
     * @param visitId visit identifier
     * @param drugId drug identifier
     * @param quantity dispensed quantity
     * @param unitPrice snapshotted unit price
     * @param dispensedOn dispense date
     * @return generated identifier
     * @throws SQLException on database failure
     */
    public int insertDrug(Connection connection, int visitId, int drugId, int quantity,
                          BigDecimal unitPrice, LocalDate dispensedOn) throws SQLException {
        String sql = "INSERT INTO visit_drug (visit_id, drug_id, quantity, unit_price_charged, "
                + "dispensed_on) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, visitId);
            statement.setInt(2, drugId);
            statement.setInt(3, quantity);
            statement.setBigDecimal(4, unitPrice);
            statement.setDate(5, java.sql.Date.valueOf(dispensedOn));
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("No generated visit drug id");
                }
                return keys.getInt(1);
            }
        }
    }

    /**
     * Lists a visit's dispensed drugs.
     *
     * @param connection connection
     * @param visitId visit identifier
     * @return dispensed drugs
     * @throws SQLException on database failure
     */
    public List<VisitDrug> drugs(Connection connection, int visitId) throws SQLException {
        String sql = "SELECT vd.visit_drug_id, vd.visit_id, vd.drug_id, d.name AS drug_name, d.unit, "
                + "vd.quantity, vd.unit_price_charged, vd.dispensed_on FROM visit_drug vd "
                + "JOIN drug d ON vd.drug_id = d.drug_id WHERE vd.visit_id = ? "
                + "ORDER BY vd.dispensed_on, vd.visit_drug_id";
        List<VisitDrug> drugs = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, visitId);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    drugs.add(Rows.visitDrug(rows));
                }
            }
        }
        return drugs;
    }

    /**
     * Inserts a performed service.
     *
     * @param connection connection
     * @param visitId visit identifier
     * @param serviceId service identifier
     * @param performedBy staff identifier
     * @param quantity quantity
     * @param unitPrice snapshotted unit price
     * @return generated identifier
     * @throws SQLException on database failure
     */
    public int insertService(Connection connection, int visitId, int serviceId, int performedBy,
                             int quantity, BigDecimal unitPrice) throws SQLException {
        String sql = "INSERT INTO visit_service (visit_id, service_id, performed_by, quantity, "
                + "unit_price_charged) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, visitId);
            statement.setInt(2, serviceId);
            statement.setInt(3, performedBy);
            statement.setInt(4, quantity);
            statement.setBigDecimal(5, unitPrice);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("No generated visit service id");
                }
                return keys.getInt(1);
            }
        }
    }

    /**
     * Lists a visit's performed services.
     *
     * @param connection connection
     * @param visitId visit identifier
     * @return performed services
     * @throws SQLException on database failure
     */
    public List<VisitService> services(Connection connection, int visitId) throws SQLException {
        String sql = "SELECT vs.visit_service_id, vs.visit_id, vs.service_id, s.code AS service_code, "
                + "s.name AS service_name, vs.performed_by, "
                + "CONCAT(st.first_name, ' ', st.last_name) AS performed_by_name, vs.quantity, "
                + "vs.unit_price_charged FROM visit_service vs "
                + "JOIN service s ON vs.service_id = s.service_id "
                + "JOIN staff st ON vs.performed_by = st.staff_id "
                + "WHERE vs.visit_id = ? ORDER BY vs.visit_service_id";
        List<VisitService> services = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, visitId);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    services.add(Rows.visitService(rows));
                }
            }
        }
        return services;
    }
}
