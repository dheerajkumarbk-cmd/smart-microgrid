package microgrid.app;

import microgrid.grid.GridListener;
import microgrid.grid.HourReport;

/**
 * OBSERVER: listens to the grid and prints a short alert line after every hour
 * in which something important happened (a building cut, battery low, energy wasted).
 * The Microgrid does not know this class exists; it only knows "a GridListener".
 */
public class AlertPrinter implements GridListener {

    @Override
    public void hourFinished(HourReport report) {
        for (String event : report.events()) {
            if (event.contains("CUT OFF") || event.startsWith("WARNING")) {
                System.out.println("  [ALERT " + Console.hh(report.hour()) + "] " + event);
            }
        }
    }
}
