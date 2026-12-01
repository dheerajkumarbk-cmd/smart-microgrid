package microgrid.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/** JDBC implementation of NotificationRepository (PreparedStatement + try-with-resources). */
public class JdbcNotificationRepository implements NotificationRepository {

    private final Database db;

    public JdbcNotificationRepository(Database db) {
        this.db = db;
    }

    @Override
    public int insert(String level, String title, String message, Integer hour) {
        String sql = "INSERT INTO notifications (level, title, message, sim_hour) VALUES (?, ?, ?, ?)";
        try (Connection con = db.getConnection();
             PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, level);
            ps.setString(2, title);
            ps.setString(3, message);
            if (hour == null) ps.setNull(4, Types.INTEGER); else ps.setInt(4, hour);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not save the notification", e);
        }
    }

    /** The index on (is_read, created_at) and the primary key keep these queries fast. */
    @Override
    public List<NotificationRecord> findNewerThan(int afterId, int limit) {
        String sql = "SELECT id, level, title, message, sim_hour, created_at, is_read "
                   + "FROM notifications WHERE id > ? ORDER BY id DESC LIMIT ?";
        try (Connection con = db.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, afterId);
            ps.setInt(2, limit);
            try (ResultSet rs = ps.executeQuery()) {
                List<NotificationRecord> list = new ArrayList<>();
                while (rs.next()) {
                    int hour = rs.getInt("sim_hour");
                    Integer hourOrNull = rs.wasNull() ? null : hour;   // SQL NULL -> Java null
                    list.add(new NotificationRecord(rs.getInt("id"), rs.getString("level"),
                            rs.getString("title"), rs.getString("message"), hourOrNull,
                            SqlValues.toLocal(rs.getTimestamp("created_at")), rs.getBoolean("is_read")));
                }
                return list;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not load notifications", e);
        }
    }

    @Override
    public int countUnread() {
        try (Connection con = db.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT COUNT(*) FROM notifications WHERE is_read = FALSE");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        } catch (SQLException e) {
            throw new DataAccessException("Could not count notifications", e);
        }
    }

    @Override
    public void markAllRead() {
        try (Connection con = db.getConnection();
             PreparedStatement ps = con.prepareStatement("UPDATE notifications SET is_read = TRUE WHERE is_read = FALSE")) {
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not mark notifications as read", e);
        }
    }
}
