package hospital.config;

import java.net.URI;
import java.net.URISyntaxException;

/** Environment-based application configuration. */
public final class AppConfig {

    private static final String DEFAULT_HTTP_URL = "http://127.0.0.1:8080";

    private final String dbUrl;
    private final String dbUser;
    private final String dbPassword;
    private final DbMode dbMode;
    private final String httpHost;
    private final int httpPort;

    private AppConfig(String dbUrl, String dbUser, String dbPassword, DbMode dbMode,
                      String httpHost, int httpPort) {
        this.dbUrl = dbUrl;
        this.dbUser = dbUser;
        this.dbPassword = dbPassword;
        this.dbMode = dbMode;
        this.httpHost = httpHost;
        this.httpPort = httpPort;
    }

    /**
     * Loads and validates configuration from the environment.
     *
     * @return validated configuration
     * @throws IllegalArgumentException when a value is missing or invalid
     */
    public static AppConfig load() {
        String dbUrl = required("HOSPITAL_DB_URL");
        if (!dbUrl.startsWith("jdbc:mariadb://")) {
            throw new IllegalArgumentException("HOSPITAL_DB_URL must start with jdbc:mariadb://");
        }
        int slash = dbUrl.indexOf('/', "jdbc:mariadb://".length());
        if (slash < 0) {
            throw new IllegalArgumentException("HOSPITAL_DB_URL must include the /hospital database path");
        }
        String path = dbUrl.substring(slash);
        int query = path.indexOf('?');
        if (query >= 0) {
            path = path.substring(0, query);
        }
        if (!path.equals("/hospital")) {
            throw new IllegalArgumentException("HOSPITAL_DB_URL database name must be hospital");
        }

        String dbUser = required("HOSPITAL_DB_USER");
        String dbPassword = System.getenv("HOSPITAL_DB_PASSWORD");
        if (dbPassword == null) {
            throw new IllegalArgumentException("HOSPITAL_DB_PASSWORD is required (it may be empty)");
        }
        DbMode mode = DbMode.parse(System.getenv("HOSPITAL_DB_MODE"));

        String rawHttp = System.getenv("HOSPITAL_HTTP_URL");
        String httpUrl = rawHttp == null || rawHttp.isBlank() ? DEFAULT_HTTP_URL : rawHttp.trim();
        URI uri;
        try {
            uri = new URI(httpUrl);
        } catch (URISyntaxException ex) {
            throw new IllegalArgumentException("HOSPITAL_HTTP_URL is not a valid URL", ex);
        }
        if (!"http".equalsIgnoreCase(uri.getScheme())) {
            throw new IllegalArgumentException("HOSPITAL_HTTP_URL must use http");
        }
        String host = uri.getHost();
        if (host == null || !(host.equalsIgnoreCase("127.0.0.1") || host.equalsIgnoreCase("localhost"))) {
            throw new IllegalArgumentException("HOSPITAL_HTTP_URL host must be 127.0.0.1 or localhost");
        }
        if (uri.getPort() < 1 || uri.getPort() > 65535) {
            throw new IllegalArgumentException("HOSPITAL_HTTP_URL must include a valid port");
        }
        if (uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null) {
            throw new IllegalArgumentException("HOSPITAL_HTTP_URL must not contain userinfo, query, or fragment");
        }
        String uriPath = uri.getPath();
        if (uriPath != null && !uriPath.isEmpty() && !uriPath.equals("/")) {
            throw new IllegalArgumentException("HOSPITAL_HTTP_URL must not contain a path");
        }

        return new AppConfig(dbUrl, dbUser, dbPassword, mode, host, uri.getPort());
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " is required");
        }
        return value.trim();
    }

    /** @return configured JDBC URL */
    public String dbUrl() {
        return dbUrl;
    }

    /** @return database user */
    public String dbUser() {
        return dbUser;
    }

    /** @return database password */
    public String dbPassword() {
        return dbPassword;
    }

    /** @return database mode */
    public DbMode dbMode() {
        return dbMode;
    }

    /** @return HTTP bind host */
    public String httpHost() {
        return httpHost;
    }

    /** @return HTTP bind port */
    public int httpPort() {
        return httpPort;
    }

    /** @return JDBC URL, adding database creation when the mode requires it */
    public String jdbcUrl() {
        if (!dbMode.createsDatabase() || dbUrl.contains("createDatabaseIfNotExist=")) {
            return dbUrl;
        }
        String separator = dbUrl.contains("?") ? "&" : "?";
        return dbUrl + separator + "createDatabaseIfNotExist=true";
    }

    /** @return URL for display and logging */
    public String displayUrl() {
        return "http://" + httpHost + ":" + httpPort;
    }

    /** @return {@code true} for create modes */
    public boolean isCreateMode() {
        return dbMode.createsSchema();
    }

    /** @return {@code true} for seed modes */
    public boolean isSeedMode() {
        return dbMode.seeds();
    }

    /** @return sanitized configuration summary */
    @Override
    public String toString() {
        return "AppConfig{dbUrl=" + dbUrl + ", dbUser=" + dbUser + ", dbPassword=***, mode=" + dbMode
                + ", httpUrl=" + displayUrl() + "}";
    }
}
