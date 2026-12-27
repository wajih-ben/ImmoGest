import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Applies a SQL file using JDBC credentials passed by the wrapper script.
 * Statements are split respecting single-quoted strings, dollar-quoted
 * blocks (DO $$ ... $$), line comments and block comments, so idempotent
 * migration blocks work. SELECT results are printed (tab-separated).
 */
public final class NeonSqlApply {

    public static void main(String[] args) throws Exception {
        if (args.length < 4) {
            System.err.println("Usage: NeonSqlApply <jdbcUrl> <user> <password> <sqlFile>");
            System.exit(2);
        }
        String jdbcUrl = args[0];
        String user = args[1];
        String password = args[2];
        Path sqlFile = Path.of(args[3]);
        String sql = Files.readString(sqlFile);

        Class.forName("org.postgresql.Driver");
        try (Connection connection = DriverManager.getConnection(jdbcUrl, user, password);
             Statement statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            try {
                for (String part : splitStatements(sql)) {
                    String trimmed = part.trim();
                    if (trimmed.isEmpty()) {
                        continue;
                    }
                    String upper = trimmed.toUpperCase(Locale.ROOT);
                    if (upper.startsWith("SELECT") || upper.startsWith("WITH")) {
                        try (ResultSet rs = statement.executeQuery(trimmed)) {
                            ResultSetMetaData meta = rs.getMetaData();
                            int columns = meta.getColumnCount();
                            StringBuilder header = new StringBuilder();
                            for (int i = 1; i <= columns; i++) {
                                if (i > 1) header.append('\t');
                                header.append(meta.getColumnLabel(i));
                            }
                            System.out.println(header);
                            while (rs.next()) {
                                StringBuilder row = new StringBuilder();
                                for (int i = 1; i <= columns; i++) {
                                    if (i > 1) row.append('\t');
                                    Object value = rs.getObject(i);
                                    row.append(value == null ? "NULL" : value);
                                }
                                System.out.println(row);
                            }
                        }
                    } else {
                        statement.execute(trimmed);
                    }
                }
                connection.commit();
            } catch (Exception e) {
                connection.rollback();
                throw e;
            }
        }
        System.out.println("OK: applied " + sqlFile.toAbsolutePath());
    }

    static List<String> splitStatements(String sql) {
        List<String> statements = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int i = 0;
        int n = sql.length();
        while (i < n) {
            char c = sql.charAt(i);
            // Line comment
            if (c == '-' && i + 1 < n && sql.charAt(i + 1) == '-') {
                int end = sql.indexOf('\n', i);
                if (end < 0) end = n;
                current.append(sql, i, end);
                i = end;
                continue;
            }
            // Block comment
            if (c == '/' && i + 1 < n && sql.charAt(i + 1) == '*') {
                int end = sql.indexOf("*/", i + 2);
                end = end < 0 ? n : end + 2;
                current.append(sql, i, end);
                i = end;
                continue;
            }
            // Single-quoted string ('' is an escaped quote)
            if (c == '\'') {
                current.append(c);
                i++;
                while (i < n) {
                    char d = sql.charAt(i);
                    current.append(d);
                    i++;
                    if (d == '\'') {
                        if (i < n && sql.charAt(i) == '\'') {
                            current.append('\'');
                            i++;
                        } else {
                            break;
                        }
                    }
                }
                continue;
            }
            // Dollar-quoted block $tag$ ... $tag$
            if (c == '$') {
                int tagEnd = sql.indexOf('$', i + 1);
                if (tagEnd > i) {
                    String tag = sql.substring(i, tagEnd + 1);
                    if (tag.matches("\\$[A-Za-z_][A-Za-z0-9_]*\\$|\\$\\$")) {
                        int end = sql.indexOf(tag, tagEnd + 1);
                        end = end < 0 ? n : end + tag.length();
                        current.append(sql, i, end);
                        i = end;
                        continue;
                    }
                }
            }
            if (c == ';') {
                statements.add(current.toString());
                current.setLength(0);
                i++;
                continue;
            }
            current.append(c);
            i++;
        }
        if (!current.toString().isBlank()) {
            statements.add(current.toString());
        }
        return statements;
    }
}
