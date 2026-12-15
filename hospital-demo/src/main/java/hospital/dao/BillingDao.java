package hospital.dao;

import hospital.model.BillLine;
import hospital.model.Payment;
import hospital.model.PaymentMethod;
import hospital.model.ReceiptView;
import hospital.model.UnpaidBill;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Bill item, payment, receipt, and unpaid-bill persistence. */
public final class BillingDao {

    private static final String RECEIPT_SELECT = "SELECT pay.payment_id, p.patient_id, "
            + "CONCAT(p.first_name, ' ', p.last_name) AS patient_name, v.visit_id, v.visit_date, "
            + "pay.paid_on, pay.method, pay.amount, v.total, v.insurance_covered, "
            + "(SELECT COALESCE(SUM(x.amount), 0) FROM payment x WHERE x.visit_id = v.visit_id "
            + "AND x.method = 'CASH') AS paid_cash, "
            + "(SELECT COALESCE(SUM(x.amount), 0) FROM payment x WHERE x.visit_id = v.visit_id "
            + "AND x.method = 'INSURANCE') AS paid_insurance "
            + "FROM payment pay JOIN visit v ON pay.visit_id = v.visit_id "
            + "JOIN patient p ON v.patient_id = p.patient_id ";

    /**
     * Inserts bill lines.
     *
     * @param connection connection
     * @param visitId visit identifier
     * @param lines lines to insert
     * @throws SQLException on database failure
     */
    public void insertItems(Connection connection, int visitId, List<BillLine> lines)
            throws SQLException {
        String sql = "INSERT INTO bill_item (visit_id, item_type, description, quantity, unit_price, "
                + "line_total) VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (BillLine line : lines) {
                statement.setInt(1, visitId);
                statement.setString(2, line.type().name());
                statement.setString(3, line.description());
                statement.setInt(4, line.quantity());
                statement.setBigDecimal(5, line.unitPrice());
                statement.setBigDecimal(6, line.lineTotal());
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    /**
     * Lists a visit's bill lines.
     *
     * @param connection connection
     * @param visitId visit identifier
     * @return bill lines in insertion order
     * @throws SQLException on database failure
     */
    public List<BillLine> items(Connection connection, int visitId) throws SQLException {
        List<BillLine> lines = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT * FROM bill_item WHERE visit_id = ? ORDER BY bill_item_id")) {
            statement.setInt(1, visitId);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    lines.add(Rows.billLine(rows));
                }
            }
        }
        return lines;
    }

    /**
     * Inserts a payment.
     *
     * @param connection connection
     * @param visitId visit identifier
     * @param paidOn payment date
     * @param amount amount
     * @param method payment method
     * @return generated receipt number
     * @throws SQLException on database failure
     */
    public int insertPayment(Connection connection, int visitId, LocalDate paidOn,
                             BigDecimal amount, PaymentMethod method) throws SQLException {
        String sql = "INSERT INTO payment (visit_id, paid_on, amount, method) VALUES (?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, visitId);
            statement.setDate(2, java.sql.Date.valueOf(paidOn));
            statement.setBigDecimal(3, amount);
            statement.setString(4, method.name());
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("No generated payment id");
                }
                return keys.getInt(1);
            }
        }
    }

    /**
     * Lists a visit's payments.
     *
     * @param connection connection
     * @param visitId visit identifier
     * @return payments in date order
     * @throws SQLException on database failure
     */
    public List<Payment> payments(Connection connection, int visitId) throws SQLException {
        String sql = "SELECT pay.payment_id, pay.visit_id, p.patient_id, "
                + "CONCAT(p.first_name, ' ', p.last_name) AS patient_name, pay.paid_on, pay.amount, "
                + "pay.method FROM payment pay JOIN visit v ON pay.visit_id = v.visit_id "
                + "JOIN patient p ON v.patient_id = p.patient_id WHERE pay.visit_id = ? "
                + "ORDER BY pay.paid_on, pay.payment_id";
        List<Payment> payments = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, visitId);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    payments.add(Rows.payment(rows));
                }
            }
        }
        return payments;
    }

    /**
     * Checks whether a visit has any payment.
     *
     * @param connection connection
     * @param visitId visit identifier
     * @return {@code true} when at least one payment exists
     * @throws SQLException on database failure
     */
    public boolean hasPayments(Connection connection, int visitId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM payment WHERE visit_id = ? LIMIT 1")) {
            statement.setInt(1, visitId);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next();
            }
        }
    }

    /**
     * Finds one receipt.
     *
     * @param connection connection
     * @param paymentId receipt number
     * @return receipt, if present
     * @throws SQLException on database failure
     */
    public Optional<ReceiptView> receipt(Connection connection, int paymentId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                RECEIPT_SELECT + "WHERE pay.payment_id = ?")) {
            statement.setInt(1, paymentId);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(Rows.receipt(rows)) : Optional.empty();
            }
        }
    }

    /**
     * Lists a patient's receipts.
     *
     * @param connection connection
     * @param patientId patient identifier
     * @return receipts newest first
     * @throws SQLException on database failure
     */
    public List<ReceiptView> receiptsForPatient(Connection connection, String patientId)
            throws SQLException {
        List<ReceiptView> receipts = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                RECEIPT_SELECT + "WHERE p.patient_id = ? ORDER BY pay.paid_on DESC, pay.payment_id DESC")) {
            statement.setString(1, patientId);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    receipts.add(Rows.receipt(rows));
                }
            }
        }
        return receipts;
    }

    /**
     * Lists closed visits with a positive balance.
     *
     * @param connection connection
     * @return unpaid or partially paid bills
     * @throws SQLException on database failure
     */
    public List<UnpaidBill> unpaid(Connection connection) throws SQLException {
        String sql = "SELECT q.* FROM (SELECT v.visit_id, p.patient_id, "
                + "CONCAT(p.first_name, ' ', p.last_name) AS patient_name, v.visit_date, v.total, "
                + "v.insurance_covered, "
                + "COALESCE((SELECT SUM(x.amount) FROM payment x WHERE x.visit_id = v.visit_id), 0) AS paid, "
                + "v.total - COALESCE((SELECT SUM(x.amount) FROM payment x WHERE x.visit_id = v.visit_id), 0) "
                + "AS balance, CASE "
                + "WHEN v.total - COALESCE((SELECT SUM(x.amount) FROM payment x WHERE x.visit_id = v.visit_id), 0) <= 0 "
                + "THEN 'PAID' WHEN COALESCE((SELECT SUM(x.amount) FROM payment x WHERE x.visit_id = v.visit_id), 0) > 0 "
                + "THEN 'PARTIAL' ELSE 'UNPAID' END AS payment_status "
                + "FROM visit v JOIN patient p ON v.patient_id = p.patient_id "
                + "WHERE v.status = 'CLOSED') q WHERE q.balance > 0 "
                + "ORDER BY q.visit_date, q.visit_id";
        List<UnpaidBill> bills = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                bills.add(Rows.unpaidBill(rows));
            }
        }
        return bills;
    }
}
