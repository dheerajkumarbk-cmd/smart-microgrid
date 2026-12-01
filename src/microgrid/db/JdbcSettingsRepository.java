package microgrid.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

/** JDBC implementation of SettingsRepository. */
public class JdbcSettingsRepository implements SettingsRepository {

    private final Database db;

    public JdbcSettingsRepository(Database db) {
        this.db = db;
    }

    @Override
    public Optional<String> get(String key) {
        String sql = "SELECT setting_value FROM settings WHERE setting_key = ?";
        try (Connection con = db.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, key);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(rs.getString(1)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not read setting " + key, e);
        }
    }

    /** UPDATE first, INSERT if nothing was updated; both in one transaction. */
    @Override
    public void put(String key, String value) {
        try (Connection con = db.getConnection()) {
            con.setAutoCommit(false);
            try (PreparedStatement up = con.prepareStatement(
                         "UPDATE settings SET setting_value = ? WHERE setting_key = ?");
                 PreparedStatement in = con.prepareStatement(
                         "INSERT INTO settings (setting_value, setting_key) VALUES (?, ?)")) {
                up.setString(1, value);
                up.setString(2, key);
                if (up.executeUpdate() == 0) {
                    in.setString(1, value);
                    in.setString(2, key);
                    in.executeUpdate();
                }
                con.commit();
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not save setting " + key, e);
        }
    }
}
