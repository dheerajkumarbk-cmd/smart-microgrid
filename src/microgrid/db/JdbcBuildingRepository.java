package microgrid.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC IMPLEMENTATION of BuildingRepository: all SQL for the "buildings" table.
 *
 * Rules followed in every method:
 *  - PreparedStatement with "?" placeholders. User text is sent as DATA, never glued
 *    into the SQL string, so SQL INJECTION is impossible.
 *  - try-with-resources: connections, statements and result sets are always closed,
 *    even when an error happens.
 */
public class JdbcBuildingRepository implements BuildingRepository {

    private static final String COLUMNS =
            "id, name, type, x, y, w, h, rated_kw, notes, connected, created_at, updated_at";

    private final Database db;

    public JdbcBuildingRepository(Database db) {
        this.db = db;
    }

    @Override
    public List<BuildingRecord> findAll() {
        String sql = "SELECT " + COLUMNS + " FROM buildings ORDER BY id";
        try (Connection con = db.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<BuildingRecord> list = new ArrayList<>();
            while (rs.next()) list.add(read(rs));
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Could not load buildings", e);
        }
    }

    @Override
    public Optional<BuildingRecord> findById(int id) {
        return findOne("SELECT " + COLUMNS + " FROM buildings WHERE id = ?", id);
    }

    @Override
    public Optional<BuildingRecord> findByName(String name) {
        return findOne("SELECT " + COLUMNS + " FROM buildings WHERE LOWER(name) = LOWER(?)", name);
    }

    private Optional<BuildingRecord> findOne(String sql, Object key) {
        try (Connection con = db.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setObject(1, key);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(read(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not load the building", e);
        }
    }

    @Override
    public BuildingRecord insert(BuildingRecord b) {
        try (Connection con = db.getConnection()) {
            int id = insert(con, b);
            return findById(id).orElseThrow();
        } catch (SQLException e) {
            throw new DataAccessException("Could not save the building", e);
        }
    }

    /**
     * TRANSACTION: all default buildings are saved together. If one insert fails,
     * rollback() undoes the others, so the table is never left half-filled.
     */
    @Override
    public void insertAll(List<BuildingRecord> buildings) {
        try (Connection con = db.getConnection()) {
            con.setAutoCommit(false);          // start the transaction
            try {
                for (BuildingRecord b : buildings) insert(con, b);
                con.commit();                  // make all inserts permanent together
            } catch (SQLException e) {
                con.rollback();                // undo everything since setAutoCommit(false)
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not save the default buildings", e);
        }
    }

    private static int insert(Connection con, BuildingRecord b) throws SQLException {
        String sql = "INSERT INTO buildings (name, type, x, y, w, h, rated_kw, notes, connected) "
                   + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, b.name());
            ps.setString(2, b.type());
            ps.setInt(3, b.x());
            ps.setInt(4, b.y());
            ps.setInt(5, b.w());
            ps.setInt(6, b.h());
            ps.setBigDecimal(7, SqlValues.decimal(b.ratedKw()));
            setNullableText(ps, 8, b.notes());
            ps.setBoolean(9, b.connected());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {   // the AUTO_INCREMENT id
                if (!keys.next()) throw new SQLException("No id was generated");
                return keys.getInt(1);
            }
        }
    }

    @Override
    public BuildingRecord update(BuildingRecord b) {
        String sql = "UPDATE buildings SET name = ?, x = ?, y = ?, rated_kw = ?, notes = ?, "
                   + "updated_at = CURRENT_TIMESTAMP WHERE id = ?";
        try (Connection con = db.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, b.name());
            ps.setInt(2, b.x());
            ps.setInt(3, b.y());
            ps.setBigDecimal(4, SqlValues.decimal(b.ratedKw()));
            setNullableText(ps, 5, b.notes());
            ps.setInt(6, b.id());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not update the building", e);
        }
        return findById(b.id()).orElseThrow();
    }

    @Override
    public void setConnected(int id, boolean connected) {
        String sql = "UPDATE buildings SET connected = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?";
        try (Connection con = db.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setBoolean(1, connected);
            ps.setInt(2, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not switch the building", e);
        }
    }

    @Override
    public boolean delete(int id) {
        try (Connection con = db.getConnection();
             PreparedStatement ps = con.prepareStatement("DELETE FROM buildings WHERE id = ?")) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Could not delete the building", e);
        }
    }

    @Override
    public int count() {
        try (Connection con = db.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT COUNT(*) FROM buildings");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        } catch (SQLException e) {
            throw new DataAccessException("Could not count buildings", e);
        }
    }

    /**
     * JOIN: each building row is matched with its type row to find its priority.
     * GROUP BY: one result row per priority, with COUNT and SUM over its buildings.
     */
    @Override
    public List<PrioritySummary> summaryByPriority() {
        String sql = "SELECT t.priority, t.priority_rank, COUNT(b.id) AS buildings, "
                   + "       SUM(CASE WHEN b.connected THEN 1 ELSE 0 END) AS connected_buildings, "
                   + "       SUM(b.rated_kw) AS rated_kw "
                   + "FROM buildings b "
                   + "JOIN building_types t ON t.type = b.type "
                   + "GROUP BY t.priority, t.priority_rank "
                   + "ORDER BY t.priority_rank";
        try (Connection con = db.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<PrioritySummary> list = new ArrayList<>();
            while (rs.next()) {
                list.add(new PrioritySummary(rs.getString("priority"), rs.getInt("priority_rank"),
                        rs.getInt("buildings"), rs.getInt("connected_buildings"), rs.getDouble("rated_kw")));
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Could not build the priority summary", e);
        }
    }

    /** Turns the current ResultSet row into a BuildingRecord (ORM by hand). */
    private static BuildingRecord read(ResultSet rs) throws SQLException {
        return new BuildingRecord(
                rs.getInt("id"), rs.getString("name"), rs.getString("type"),
                rs.getInt("x"), rs.getInt("y"), rs.getInt("w"), rs.getInt("h"),
                rs.getDouble("rated_kw"), rs.getString("notes"), rs.getBoolean("connected"),
                SqlValues.toLocal(rs.getTimestamp("created_at")),
                SqlValues.toLocal(rs.getTimestamp("updated_at")));
    }

    private static void setNullableText(PreparedStatement ps, int index, String text) throws SQLException {
        if (text == null || text.isBlank()) ps.setNull(index, Types.VARCHAR);
        else ps.setString(index, text);
    }
}
