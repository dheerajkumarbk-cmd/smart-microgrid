package microgrid.db;

import java.time.LocalDateTime;

import microgrid.core.JsonBuilder;

/**
 * MODEL class: one row of the "notifications" table.
 *
 * @param hour simulated hour 0-23, or null when the message is not about one hour
 */
public record NotificationRecord(int id, String level, String title, String message,
                                 Integer hour, LocalDateTime createdAt, boolean read) {

    public String toJson() {
        return new JsonBuilder()
                .add("id", id)
                .add("level", level)
                .add("title", title)
                .add("message", message)
                .addRaw("hour", hour == null ? "null" : String.valueOf(hour))
                .add("createdAt", createdAt)
                .add("read", read)
                .build();
    }
}
