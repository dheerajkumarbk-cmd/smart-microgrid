package microgrid.db;

import java.util.List;

/** REPOSITORY for the "hourly_readings" table and the reports built from it. */
public interface ReadingRepository {

    void insert(HourlyReading reading);

    /** The highest day number stored so far (0 when the table is empty). */
    int lastDay();

    /** One summary row per simulated day, newest day first (GROUP BY). */
    List<DaySummary> dailySummaries(int maxDays);

    /** Totals over every stored hour. */
    ReadingSummary overallSummary();
}
