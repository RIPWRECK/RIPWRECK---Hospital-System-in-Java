package hospital.db;

import hospital.config.AppConfig;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.concurrent.locks.ReentrantLock;

/** Connection factory and transaction boundary. */
public final class Database {

    private final AppConfig config;
    private final ReentrantLock transactionLock = new ReentrantLock(true);
    private final ThreadLocal<Connection> activeConnection = new ThreadLocal<>();

    /** @param config database configuration */
    public Database(AppConfig config) {
        this.config = config;
    }

    /**
     * Opens a connection.
     *
     * @return a new connection
     * @throws SQLException on connection failure
     */
    public Connection connect() throws SQLException {
        return DriverManager.getConnection(config.jdbcUrl(), config.dbUser(), config.dbPassword());
    }

    /**
     * Executes read-only work in a fresh connection.
     *
     * @param work work to run
     * @param <T> result type
     * @return the result
     * @throws SQLException on database failure
     */
    public <T> T read(SqlWork<T> work) throws SQLException {
        try (Connection connection = connect()) {
            return work.apply(connection);
        }
    }

    /**
     * Executes work in a serialized transaction. Nested calls on the same thread reuse the
     * active connection and transaction.
     *
     * @param work work to run
     * @param <T> result type
     * @return the result
     * @throws SQLException on database failure
     */
    public <T> T transaction(SqlWork<T> work) throws SQLException {
        Connection existing = activeConnection.get();
        if (existing != null) {
            return work.apply(existing);
        }
        transactionLock.lock();
        try (Connection connection = connect()) {
            connection.setAutoCommit(false);
            activeConnection.set(connection);
            try {
                T result = work.apply(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException | Error ex) {
                rollbackQuietly(connection);
                throw ex;
            } finally {
                activeConnection.remove();
            }
        } finally {
            transactionLock.unlock();
        }
    }

    private void rollbackQuietly(Connection connection) {
        try {
            connection.rollback();
        } catch (SQLException ignored) {
            // The original failure is more useful.
        }
    }
}
