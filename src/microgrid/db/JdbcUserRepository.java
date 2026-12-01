package microgrid.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

import microgrid.auth.User;
import microgrid.auth.UserAccount;

/**
 * JDBC implementation of UserRepository.
 * The username typed on the login page goes into a PreparedStatement parameter,
 * so input like  ' OR '1'='1  is just a (wrong) name, not SQL.
 */
public class JdbcUserRepository implements UserRepository {

    private final Database db;

    public JdbcUserRepository(Database db) {
        this.db = db;
    }

    @Override
    public Optional<UserAccount> findByUsername(String username) {
        String sql = "SELECT id, username, display_name, role, password_hash, password_salt "
                   + "FROM users WHERE username = ?";
        try (Connection con = db.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                User user = new User(rs.getInt("id"), rs.getString("username"),
                        rs.getString("display_name"), rs.getString("role"));
                return Optional.of(new UserAccount(user, rs.getString("password_hash"), rs.getString("password_salt")));
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not load the user", e);
        }
    }

    @Override
    public void insert(String username, String displayName, String role, String passwordHash, String passwordSalt) {
        String sql = "INSERT INTO users (username, display_name, role, password_hash, password_salt) "
                   + "VALUES (?, ?, ?, ?, ?)";
        try (Connection con = db.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, displayName);
            ps.setString(3, role);
            ps.setString(4, passwordHash);
            ps.setString(5, passwordSalt);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not save the user", e);
        }
    }
}
