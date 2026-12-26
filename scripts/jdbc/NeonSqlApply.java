import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;

/** Applies a simple SQL file (statements separated by ;) using JDBC env credentials. */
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
            for (String part : sql.split(";")) {
                String trimmed = part.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                String withoutLineComments = stripLineComments(trimmed);
                if (withoutLineComments.isBlank()) {
                    continue;
                }
                statement.execute(withoutLineComments);
            }
            connection.commit();
        }
        System.out.println("OK: applied " + sqlFile.toAbsolutePath());
    }

    private static String stripLineComments(String block) {
        StringBuilder sb = new StringBuilder();
        for (String line : block.split("\\R")) {
            String t = line.trim();
            if (t.startsWith("--")) {
                continue;
            }
            sb.append(line).append('\n');
        }
        return sb.toString().trim();
    }
}