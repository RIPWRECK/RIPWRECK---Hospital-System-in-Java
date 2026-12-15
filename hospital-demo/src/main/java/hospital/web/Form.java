package hospital.web;

import com.sun.net.httpserver.HttpExchange;
import hospital.error.ValidationException;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Map;

/** HTML form and query-string parsing with validation. */
public final class Form {

    private static final int MAX_BODY = 1_048_576;

    private Form() {
    }

    /**
     * Reads an application/x-www-form-urlencoded request body.
     *
     * @param exchange HTTP exchange
     * @return decoded values
     * @throws IOException on body read failure
     */
    public static Map<String, String> read(HttpExchange exchange) throws IOException {
        byte[] bytes = exchange.getRequestBody().readNBytes(MAX_BODY + 1);
        if (bytes.length > MAX_BODY) {
            throw new ValidationException("Form body is too large");
        }
        return parse(new String(bytes, StandardCharsets.UTF_8));
    }

    /**
     * Reads query-string values.
     *
     * @param exchange HTTP exchange
     * @return decoded values
     */
    public static Map<String, String> query(HttpExchange exchange) {
        String query = exchange.getRequestURI().getRawQuery();
        return query == null ? new HashMap<>() : parse(query);
    }

    /**
     * Requires a non-blank trimmed value.
     *
     * @param values form values
     * @param key field name
     * @return trimmed value
     */
    public static String required(Map<String, String> values, String key) {
        String value = optional(values, key);
        if (value == null) {
            throw new ValidationException(label(key) + " is required");
        }
        return value;
    }

    /**
     * Returns a trimmed value or {@code null} when absent or blank.
     *
     * @param values form values
     * @param key field name
     * @return trimmed value or {@code null}
     */
    public static String optional(Map<String, String> values, String key) {
        String value = values.get(key);
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /**
     * Returns a trimmed value, possibly empty.
     *
     * @param values form values
     * @param key field name
     * @return trimmed value
     */
    public static String trimmed(Map<String, String> values, String key) {
        String value = values.get(key);
        return value == null ? "" : value.trim();
    }

    /**
     * Parses a required bounded integer.
     *
     * @param values form values
     * @param key field name
     * @param min minimum
     * @param max maximum
     * @return integer
     */
    public static int integer(Map<String, String> values, String key, int min, int max) {
        String value = required(values, key);
        try {
            int parsed = Integer.parseInt(value);
            if (parsed < min || parsed > max) {
                throw new ValidationException(label(key) + " must be between " + min + " and " + max);
            }
            return parsed;
        } catch (NumberFormatException ex) {
            throw new ValidationException(label(key) + " must be a whole number");
        }
    }

    /**
     * Parses an optional bounded integer.
     *
     * @param values form values
     * @param key field name
     * @param min minimum
     * @param max maximum
     * @return integer or {@code null}
     */
    public static Integer optionalInteger(Map<String, String> values, String key, int min, int max) {
        if (optional(values, key) == null) {
            return null;
        }
        return integer(values, key, min, max);
    }

    /**
     * Parses a required bounded money value with at most two decimals.
     *
     * @param values form values
     * @param key field name
     * @param min minimum
     * @param max maximum
     * @return decimal
     */
    public static BigDecimal decimal(Map<String, String> values, String key, BigDecimal min,
                                     BigDecimal max) {
        String value = required(values, key);
        BigDecimal parsed;
        try {
            parsed = new BigDecimal(value);
        } catch (NumberFormatException ex) {
            throw new ValidationException(label(key) + " must be a number");
        }
        if (parsed.stripTrailingZeros().scale() > 2) {
            throw new ValidationException(label(key) + " may have at most two decimal places");
        }
        if (parsed.compareTo(min) < 0 || parsed.compareTo(max) > 0) {
            throw new ValidationException(label(key) + " must be between " + min.toPlainString()
                    + " and " + max.toPlainString());
        }
        return parsed.setScale(2, java.math.RoundingMode.UNNECESSARY);
    }

    /**
     * Parses a required date.
     *
     * @param values form values
     * @param key field name
     * @return date
     */
    public static LocalDate date(Map<String, String> values, String key) {
        String value = required(values, key);
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException ex) {
            throw new ValidationException(label(key) + " must use yyyy-MM-dd");
        }
    }

    /**
     * Parses an optional date.
     *
     * @param values form values
     * @param key field name
     * @return date or {@code null}
     */
    public static LocalDate optionalDate(Map<String, String> values, String key) {
        return optional(values, key) == null ? null : date(values, key);
    }

    /**
     * Parses a required enum value.
     *
     * @param values form values
     * @param key field name
     * @param type enum class
     * @param <E> enum type
     * @return enum value
     */
    public static <E extends Enum<E>> E enumValue(Map<String, String> values, String key,
                                                  Class<E> type) {
        String value = required(values, key);
        try {
            return Enum.valueOf(type, value);
        } catch (IllegalArgumentException ex) {
            throw new ValidationException(label(key) + " is not valid");
        }
    }

    /**
     * Parses an optional enum value.
     *
     * @param values form values
     * @param key field name
     * @param type enum class
     * @param <E> enum type
     * @return enum value or {@code null}
     */
    public static <E extends Enum<E>> E optionalEnum(Map<String, String> values, String key,
                                                     Class<E> type) {
        return optional(values, key) == null ? null : enumValue(values, key, type);
    }

    /**
     * Parses a positive record identifier.
     *
     * @param values form values
     * @param key field name
     * @return identifier
     */
    public static int id(Map<String, String> values, String key) {
        return integer(values, key, 1, Integer.MAX_VALUE);
    }

    /**
     * Requires a condition.
     *
     * @param condition condition
     * @param message validation message
     */
    public static void require(boolean condition, String message) {
        if (!condition) {
            throw new ValidationException(message);
        }
    }

    private static Map<String, String> parse(String encoded) {
        Map<String, String> values = new HashMap<>();
        if (encoded == null || encoded.isEmpty()) {
            return values;
        }
        for (String pair : encoded.split("&")) {
            if (pair.isEmpty()) {
                continue;
            }
            int equals = pair.indexOf('=');
            String key = equals < 0 ? pair : pair.substring(0, equals);
            String value = equals < 0 ? "" : pair.substring(equals + 1);
            try {
                values.put(URLDecoder.decode(key, StandardCharsets.UTF_8),
                        URLDecoder.decode(value, StandardCharsets.UTF_8));
            } catch (IllegalArgumentException ex) {
                throw new ValidationException("Malformed form or query data");
            }
        }
        return values;
    }

    private static String label(String key) {
        if (key == null || key.isEmpty()) {
            return "Value";
        }
        String spaced = key.replace('_', ' ');
        return Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }
}
