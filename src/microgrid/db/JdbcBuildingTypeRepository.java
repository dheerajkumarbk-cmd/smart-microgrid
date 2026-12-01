package microgrid.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import microgrid.core.Priority;
import microgrid.loads.BuildingType;

/** JDBC implementation of BuildingTypeRepository. */
public class JdbcBuildingTypeRepository implements BuildingTypeRepository {

    private final Database db;

    public JdbcBuildingTypeRepository(Database db) {
        this.db = db;
    }

    /**
     * "Upsert" that works on every database: try an UPDATE first; if no row was
     * changed the type is new, so INSERT it. All rows are written in one
     * TRANSACTION (commit at the end, rollback on any error).
     */
    @Override
    public void saveAll(List<BuildingType> types) {
        String update = "UPDATE building_types SET priority = ?, priority_rank = ?, default_rated_kw = ?, "
                      + "footprint_w = ?, footprint_h = ?, description = ? WHERE type = ?";
        String insert = "INSERT INTO building_types (priority, priority_rank, default_rated_kw, "
                      + "footprint_w, footprint_h, description, type) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection con = db.getConnection()) {
            con.setAutoCommit(false);
            try (PreparedStatement up = con.prepareStatement(update);
                 PreparedStatement in = con.prepareStatement(insert)) {
                for (BuildingType t : types) {
                    bind(up, t);
                    if (up.executeUpdate() == 0) {
                        bind(in, t);
                        in.executeUpdate();
                    }
                }
                con.commit();
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not save building types", e);
        }
    }

    /** Both statements use the same parameter order, so one bind method serves both. */
    private static void bind(PreparedStatement ps, BuildingType t) throws SQLException {
        ps.setString(1, t.priority().getLabel());
        ps.setInt(2, t.priority().getRank());
        ps.setBigDecimal(3, SqlValues.decimal(t.defaultRatedKw()));
        ps.setInt(4, t.width());
        ps.setInt(5, t.height());
        ps.setString(6, t.description());
        ps.setString(7, t.type());
    }

    @Override
    public List<BuildingType> findAll() {
        String sql = "SELECT type, priority_rank, default_rated_kw, footprint_w, footprint_h, description "
                   + "FROM building_types ORDER BY priority_rank, type";
        try (Connection con = db.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<BuildingType> list = new ArrayList<>();
            while (rs.next()) {
                list.add(new BuildingType(rs.getString("type"), priorityOfRank(rs.getInt("priority_rank")),
                        rs.getDouble("default_rated_kw"), rs.getInt("footprint_w"), rs.getInt("footprint_h"),
                        rs.getString("description")));
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Could not load building types", e);
        }
    }

    private static Priority priorityOfRank(int rank) {
        for (Priority p : Priority.values()) {
            if (p.getRank() == rank) return p;
        }
        throw new IllegalStateException("Unknown priority rank " + rank);
    }
}
