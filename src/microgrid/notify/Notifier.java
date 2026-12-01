package microgrid.notify;

/**
 * INTERFACE: anything that can raise a notification for the operator.
 * The database-backed NotificationService implements it; the grid, the AI
 * advisor and the live-weather service only know this interface, so they
 * do not depend on how notifications are stored (loose coupling).
 */
public interface Notifier {

    enum Level { INFO, WARN, CRITICAL }

    /**
     * @param level   how serious it is
     * @param title   short headline, e.g. "Load shedding started"
     * @param message one plain-English sentence with the details
     * @param hour    simulated hour (0-23) it refers to, or -1 if not tied to an hour
     */
    void notify(Level level, String title, String message, int hour);
}
