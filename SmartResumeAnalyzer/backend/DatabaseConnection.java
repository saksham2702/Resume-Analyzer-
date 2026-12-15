import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class DatabaseConnection {
    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/careerfit?serverTimezone=UTC";

    private DatabaseConnection() {
    }

    public static Connection getConnection() throws SQLException {
        String url = environmentValue("CAREERFIT_DB_URL", DEFAULT_URL);
        String username = environmentValue("CAREERFIT_DB_USER", "root");
        String password = System.getenv("CAREERFIT_DB_PASSWORD");
        if (password == null) {
            password = "";
        }
        return DriverManager.getConnection(url, username, password);
    }

    private static String environmentValue(String name, String defaultValue) {
        String value = System.getenv(name);
        return value == null || value.trim().isEmpty() ? defaultValue : value.trim();
    }
}
