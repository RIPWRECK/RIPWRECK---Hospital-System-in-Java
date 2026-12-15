package hospital.db;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Reads and splits bundled SQL scripts. */
public final class SqlScript {

    private SqlScript() {
    }

    /**
     * Reads a UTF-8 classpath resource.
     *
     * @param resource resource path such as {@code db/schema.sql}
     * @return file contents
     */
    public static String read(String resource) {
        try (InputStream input = SqlScript.class.getResourceAsStream("/" + resource)) {
            if (input == null) {
                throw new IllegalArgumentException("Missing SQL resource: " + resource);
            }
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot read SQL resource: " + resource, ex);
        }
    }

    /**
     * Splits a script into statements, ignoring line comments and blank lines.
     *
     * @param script script text
     * @return statements without trailing semicolons
     */
    public static List<String> statements(String script) {
        StringBuilder cleaned = new StringBuilder();
        for (String line : script.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("--")) {
                continue;
            }
            cleaned.append(line).append('\n');
        }

        List<String> statements = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean singleQuote = false;
        boolean doubleQuote = false;
        for (int i = 0; i < cleaned.length(); i++) {
            char ch = cleaned.charAt(i);
            if (ch == '\'' && !doubleQuote) {
                if (singleQuote && i + 1 < cleaned.length() && cleaned.charAt(i + 1) == '\'') {
                    current.append(ch).append(cleaned.charAt(++i));
                    continue;
                }
                singleQuote = !singleQuote;
            } else if (ch == '"' && !singleQuote) {
                doubleQuote = !doubleQuote;
            } else if (ch == ';' && !singleQuote && !doubleQuote) {
                String statement = current.toString().trim();
                if (!statement.isEmpty()) {
                    statements.add(statement);
                }
                current.setLength(0);
                continue;
            }
            current.append(ch);
        }
        String last = current.toString().trim();
        if (!last.isEmpty()) {
            statements.add(last);
        }
        return statements;
    }
}
