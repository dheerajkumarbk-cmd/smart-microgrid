package microgrid.report;

import java.util.function.Consumer;

import microgrid.db.DataAccessException;
import microgrid.db.HourlyReading;
import microgrid.db.ReadingRepository;
import microgrid.grid.HourReport;
import microgrid.grid.Microgrid;

/**
 * OBSERVER: after every simulated hour, saves one row into the hourly_readings table.
 * These rows are the history that the reports (GROUP BY queries) are built from.
 */
public class ReadingRecorder implements Consumer<HourReport> {

    private final Microgrid grid;
    private final ReadingRepository readings;

    public ReadingRecorder(Microgrid grid, ReadingRepository readings) {
        this.grid = grid;
        this.readings = readings;
    }

    @Override
    public void accept(HourReport r) {
        HourlyReading row = new HourlyReading(grid.getDay(), r.getHour(), grid.getWeather().name(),
                r.getDemandKw(), r.getSuppliedKw(), r.getRenewableKw(),
                r.getCostRupees(), r.getCo2Kg(), r.getBatteryPercent());
        try {
            readings.insert(row);
        } catch (DataAccessException e) {
            // Reports are a bonus: a failed insert must not stop the simulation.
            System.err.println("Hourly reading not saved: " + e.getMessage());
        }
    }
}
