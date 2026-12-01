package microgrid.notify;

import java.util.List;

import microgrid.db.DataAccessException;
import microgrid.db.NotificationRecord;
import microgrid.db.NotificationRepository;

/**
 * IMPLEMENTS the Notifier INTERFACE by saving every notification in the database.
 *
 * The grid watcher, the building service, the AI advisor and the live-weather module
 * all call notify(...) on a Notifier. None of them knows that a database is used:
 * that is LOOSE COUPLING through an interface.
 */
public class NotificationService implements Notifier {

    public static final int MAX_ITEMS = 50;

    private final NotificationRepository repository;

    public NotificationService(NotificationRepository repository) {
        this.repository = repository;
    }

    @Override
    public void notify(Level level, String title, String message, int hour) {
        Integer simHour = (hour >= 0 && hour <= 23) ? hour : null;   // -1 means "not tied to an hour"
        try {
            repository.insert(level.name(), title, message, simHour);
        } catch (DataAccessException e) {
            // A failed notification must never stop the simulation: report it and carry on.
            System.err.println("Notification not saved (" + title + "): " + e.getMessage());
        }
    }

    /** Newest first, only ids greater than afterId. */
    public List<NotificationRecord> newerThan(int afterId) {
        return repository.findNewerThan(afterId, MAX_ITEMS);
    }

    public int unreadCount() {
        return repository.countUnread();
    }

    public void markAllRead() {
        repository.markAllRead();
    }
}
