package hospital.db;

import java.sql.Connection;
import java.sql.SQLException;

/** Work to execute with a database connection. */
@FunctionalInterface
public interface SqlWork<T> {

    /**
     * Executes work.
     *
     * @param connection active connection
     * @return result
     * @throws SQLException on database failure
     */
    T apply(Connection connection) throws SQLException;
}
