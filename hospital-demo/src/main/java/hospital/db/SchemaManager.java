package hospital.db;

import hospital.config.AppConfig;
import hospital.config.DbMode;
import hospital.error.AppException;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Logger;

/** Applies and verifies the database mode. */
public final class SchemaManager {

    private static final Logger LOG = Logger.getLogger(SchemaManager.class.getName());

    private static final List<String> TABLES = List.of(
            "patient", "specialty", "staff", "bed_rate", "ward", "bed", "visit",
            "staff_assignment", "consultation", "drug", "visit_drug", "service",
            "visit_service", "billing_setting", "bill_item", "payment");

    private final Database database;
    private final AppConfig config;

    /**
     * Creates a schema manager.
     *
     * @param database database
     * @param config configuration
     */
    public SchemaManager(Database database, AppConfig config) {
        this.database = database;
        this.config = config;
    }

    /** Applies the configured database mode. */
    public void apply() {
        try {
            database.transaction(connection -> {
                Set<String> existing = existingTables(connection);
                boolean complete = existing.containsAll(TABLES);
                boolean empty = existing.isEmpty();
                if (!empty && !complete) {
                    abort("partial schema; missing tables: " + missing(existing));
                }
                DbMode mode = config.dbMode();
                if (mode == DbMode.CREATE || mode == DbMode.CREATE_AND_SEED) {
                    if (!empty) {
                        abort("tables already exist");
                    }
                    runScript(connection, "db/schema.sql");
                    if (mode == DbMode.CREATE_AND_SEED) {
                        runScript(connection, "db/seed.sql");
                    }
                } else if (mode == DbMode.SEED) {
                    verifyComplete(connection);
                    if (!isEmpty(connection)) {
                        abort("schema contains data");
                    }
                    runScript(connection, "db/seed.sql");
                } else {
                    verifyComplete(connection);
                    LOG.info("Using existing schema; no DDL or DML applied");
                }
                return null;
            });
        } catch (SQLException ex) {
            abort("database access failed: " + ex.getMessage());
        }
    }

    private Set<String> existingTables(Connection connection) throws SQLException {
        Set<String> tables = new LinkedHashSet<>();
        DatabaseMetaData metadata = connection.getMetaData();
        try (ResultSet rows = metadata.getTables(connection.getCatalog(), null, "%", new String[]{"TABLE"})) {
            while (rows.next()) {
                tables.add(rows.getString("TABLE_NAME").toLowerCase(Locale.ROOT));
            }
        }
        return tables;
    }

    /**
     * Checks that every expected table holds no rows.
     *
     * @param connection connection
     * @return {@code true} when all expected tables are empty
     * @throws SQLException on database failure
     */
    private boolean isEmpty(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            for (String table : TABLES) {
                try (ResultSet rows = statement.executeQuery("SELECT 1 FROM " + table + " LIMIT 1")) {
                    if (rows.next()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /**
     * Aborts unless every expected table exists.
     *
     * @param connection connection
     * @throws SQLException on database failure
     */
    private void verifyComplete(Connection connection) throws SQLException {
        Set<String> existing = existingTables(connection);
        if (!existing.containsAll(TABLES)) {
            abort("schema is incomplete; missing tables: " + missing(existing));
        }
    }

    /**
     * Runs a resource SQL script statement by statement.
     *
     * @param connection connection
     * @param resource classpath resource
     * @throws SQLException on database failure
     */
    private void runScript(Connection connection, String resource) throws SQLException {
        List<String> statements = SqlScript.statements(SqlScript.read(resource));
        LOG.info("Running " + resource + " (" + statements.size() + " statements)");
        try (Statement statement = connection.createStatement()) {
            for (String sql : statements) {
                statement.execute(sql);
            }
        }
    }

    private List<String> missing(Set<String> existing) {
        return TABLES.stream().filter(table -> !existing.contains(table)).toList();
    }

    private void abort(String reason) {
        String message = "Database mode " + config.dbMode() + " aborted for " + config.dbUrl()
                + ": " + reason;
        LOG.severe(message);
        throw new AppException(message);
    }
}
