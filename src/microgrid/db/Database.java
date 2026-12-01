package microgrid.db;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * The single place that knows HOW to reach the database.
 *
 * It reads the connection settings (url, user, password) from data/db.properties
 * and hands out JDBC Connections. JDBC is Java's standard database API: the code
 * only talks to the java.sql INTERFACES (Connection, PreparedStatement, ResultSet),
 * and the driver jar in lib/ (H2 or MySQL) provides the real classes.
 * That is ABSTRACTION: switching database = changing the url, not the code.
 */
public final class Database {

    private final String url;
    private final String user;
    private final String password;

    /**
     * An embedded H2 database is closed when its last connection closes, and opening
     * it again is slow. We keep this one connection open for the whole run so that
     * every repository call can cheaply open (and close) its own short connection.
     */
    private Connection keepAlive;

    private Database(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    /** Reads data/db.properties and connects. */
    public static Database fromConfig(Path propertiesFile) throws IOException, SQLException {
        Properties props = new Properties();
        try (Reader in = Files.newBufferedReader(propertiesFile, StandardCharsets.UTF_8)) {
            props.load(in);
        }
        String url = props.getProperty("url");
        if (url == null || url.isBlank()) throw new IOException("No 'url' in " + propertiesFile);
        Database db = new Database(url.trim(), props.getProperty("user", ""), props.getProperty("password", ""));
        db.keepAlive = db.getConnection();
        return db;
    }

    /** A new connection. Callers must close it (use try-with-resources). */
    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    /**
     * Runs an SQL script such as data/schema.sql.
     * Lines starting with "--" are comments; statements end with ";".
     */
    public void runScript(Path sqlFile) throws IOException, SQLException {
        List<String> statements = splitStatements(Files.readString(sqlFile, StandardCharsets.UTF_8));
        try (Connection con = getConnection(); Statement st = con.createStatement()) {
            for (String sql : statements) st.execute(sql);
        }
    }

    private static List<String> splitStatements(String script) {
        StringBuilder withoutComments = new StringBuilder();
        for (String line : script.split("\\R")) {
            if (!line.trim().startsWith("--")) withoutComments.append(line).append('\n');
        }
        List<String> statements = new ArrayList<>();
        for (String part : withoutComments.toString().split(";")) {
            if (!part.isBlank()) statements.add(part.trim());
        }
        return statements;
    }

    /** Which database we use, for the start-up message (never shows the password). */
    public String describe() {
        return url;
    }
}
