package hospital.config;

import java.util.Locale;

/** Database startup mode. */
public enum DbMode {
    CREATE,
    SEED,
    CREATE_AND_SEED,
    USE;

    /**
     * Parses a mode, defaulting blank input to {@link #USE}.
     *
     * @param raw raw value
     * @return parsed mode
     * @throws IllegalArgumentException when the value is unknown
     */
    public static DbMode parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return USE;
        }
        try {
            return valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Unknown HOSPITAL_DB_MODE: " + raw);
        }
    }

    /** @return {@code true} when the database may be created */
    public boolean createsDatabase() {
        return this == CREATE || this == CREATE_AND_SEED;
    }

    /** @return {@code true} when the schema is created */
    public boolean createsSchema() {
        return this == CREATE || this == CREATE_AND_SEED;
    }

    /** @return {@code true} when seed data is loaded */
    public boolean seeds() {
        return this == SEED || this == CREATE_AND_SEED;
    }

    /** @return {@code true} for {@link #USE} */
    public boolean usesExisting() {
        return this == USE;
    }
}
