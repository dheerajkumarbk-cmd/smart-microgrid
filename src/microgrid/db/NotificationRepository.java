package microgrid.db;

import java.util.List;

/** REPOSITORY for the "notifications" table. */
public interface NotificationRepository {

    /**
     * Saves a new notification.
     * @param hour simulated hour 0-23, or null
     * @return the generated id
     */
    int insert(String level, String title, String message, Integer hour);

    /** Newest first, only ids greater than afterId, at most limit rows. */
    List<NotificationRecord> findNewerThan(int afterId, int limit);

    int countUnread();

    /** Marks every unread notification as read. */
    void markAllRead();
}
