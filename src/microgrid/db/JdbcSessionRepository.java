package microgrid.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Optional;

import microgrid.auth.User;

/** JDBC implementation of SessionRepository. */
public class JdbcSessionRepository implements SessionRepository {

    private final Database db;

    public JdbcSessionRepository(Database db) {
        this.db = db;
    }

    @Override
    public void create(String token, int userId, LocalDateTime expiresAt) {
        String sql = "INSERT INTO sessions (token, user_id, expires_at) VALUES (?, ?, ?)";
        try (Connection con = db.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, token);
            ps.setInt(2, userId);
            ps.setTimestamp(3, Timestamp.valueOf(expiresAt));
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not save the session", e);
        }
    }

    /** INNER JOIN: a session row is only useful together with the user row it points to. */
    @Override
    public Optional<User> findUser(String token, LocalDateTime now) {
        String sql = "SELECT u.id, u.username, u.display_name, u.role "
                   + "FROM sessions s JOIN users u ON u.id = s.user_id "
                   + "WHERE s.token = ? AND s.expires_at > ?";
        try (Connection con = db.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, token);
            ps.setTimestamp(2, Timestamp.valueOf(now));
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                return Optional.of(new User(rs.getInt("id"), rs.getString("username"),
                        rs.getString("display_name"), rs.getString("role")));
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not check the session", e);
        }
    }

    @Override
    public void delete(String token) {
        try (Connection con = db.getConnection();
             PreparedStatement ps = con.prepareStatement("DELETE FROM sessions WHERE token = ?")) {
            ps.setString(1, token);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not delete the session", e);
        }
    }

    @Override
    public void deleteExpired(LocalDateTime now) {
        try (Connection con = db.getConnection();
             PreparedStatement ps = con.prepareStatement("DELETE FROM sessions WHERE expires_at <= ?")) {
            ps.setTimestamp(1, Timestamp.valueOf(now));
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not clean up old sessions", e);
        }
    }
}
