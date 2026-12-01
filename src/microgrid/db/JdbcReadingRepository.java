package microgrid.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC implementation of ReadingRepository.
 * The reports are AGGREGATE QUERIES: the database does the adding up (SUM, AVG, COUNT, MIN)
 * and GROUP BY splits the rows into one group per day.
 */
public class JdbcReadingRepository implements ReadingRepository {

    /** The same aggregate columns are used for "per day" and for "all days". */
    private static final String AGGREGATES =
            "COUNT(*) AS hours, "
          + "SUM(demand_kw) AS demand_kwh, "
          + "SUM(supplied_kw) AS supplied_kwh, "
          + "SUM(cost_rs) AS cost_rs, "
          + "SUM(co2_kg) AS co2_kg, "
          + "SUM(CASE WHEN supplied_kw < demand_kw THEN 1 ELSE 0 END) AS shortage_hours, "
          + "AVG(CASE WHEN supplied_kw > 0 THEN renewable_kw * 100.0 / supplied_kw ELSE 0 END) AS avg_renewable_pct, "
          + "MIN(battery_pct) AS min_battery_pct";

    private final Database db;

    public JdbcReadingRepository(Database db) {
        this.db = db;
    }

    @Override
    public void insert(HourlyReading r) {
        String sql = "INSERT INTO hourly_readings (sim_day, sim_hour, weather, demand_kw, supplied_kw, "
                   + "renewable_kw, cost_rs, co2_kg, battery_pct) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection con = db.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, r.day());
            ps.setInt(2, r.hour());
            ps.setString(3, r.weather());
            ps.setBigDecimal(4, SqlValues.decimal(r.demandKw()));
            ps.setBigDecimal(5, SqlValues.decimal(r.suppliedKw()));
            ps.setBigDecimal(6, SqlValues.decimal(r.renewableKw()));
            ps.setBigDecimal(7, SqlValues.decimal(r.costRs()));
            ps.setBigDecimal(8, SqlValues.decimal(r.co2Kg()));
            ps.setBigDecimal(9, SqlValues.decimal(r.batteryPercent()));
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not save the hourly reading", e);
        }
    }

    @Override
    public int lastDay() {
        try (Connection con = db.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT COALESCE(MAX(sim_day), 0) FROM hourly_readings");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        } catch (SQLException e) {
            throw new DataAccessException("Could not read the last day", e);
        }
    }

    @Override
    public List<DaySummary> dailySummaries(int maxDays) {
        String sql = "SELECT sim_day, " + AGGREGATES + " FROM hourly_readings "
                   + "GROUP BY sim_day ORDER BY sim_day DESC LIMIT ?";
        try (Connection con = db.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, maxDays);
            try (ResultSet rs = ps.executeQuery()) {
                List<DaySummary> days = new ArrayList<>();
                while (rs.next()) days.add(new DaySummary(rs.getInt("sim_day"), readSummary(rs)));
                return days;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not build the daily report", e);
        }
    }

    @Override
    public ReadingSummary overallSummary() {
        try (Connection con = db.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT " + AGGREGATES + " FROM hourly_readings");
             ResultSet rs = ps.executeQuery()) {
            rs.next();   // an aggregate without GROUP BY always returns exactly one row
            return readSummary(rs);
        } catch (SQLException e) {
            throw new DataAccessException("Could not build the overall report", e);
        }
    }

    /** SUM/AVG/MIN of no rows is NULL; getDouble() turns NULL into 0, which is what we want. */
    private static ReadingSummary readSummary(ResultSet rs) throws SQLException {
        return new ReadingSummary(rs.getInt("hours"), rs.getDouble("demand_kwh"), rs.getDouble("supplied_kwh"),
                rs.getDouble("cost_rs"), rs.getDouble("co2_kg"), rs.getInt("shortage_hours"),
                rs.getDouble("avg_renewable_pct"), rs.getDouble("min_battery_pct"));
    }
}
