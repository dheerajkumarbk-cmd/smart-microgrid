package microgrid.web;

import java.util.ArrayList;
import java.util.List;

import microgrid.core.Json;
import microgrid.core.JsonBuilder;
import microgrid.db.NotificationRecord;
import microgrid.notify.NotificationService;

/** API for the operator's notifications (stored in the database). */
public class NotificationController {

    private final NotificationService notifications;

    public NotificationController(NotificationService notifications) {
        this.notifications = notifications;
    }

    public void registerRoutes(Router router) {
        router.get("/api/notifications", req -> {
            List<String> items = new ArrayList<>();
            for (NotificationRecord n : notifications.newerThan(req.queryInt("after", 0))) items.add(n.toJson());
            return Response.ok(new JsonBuilder()
                    .add("unread", notifications.unreadCount())
                    .addRaw("items", Json.array(items))
                    .build());
        });
        router.post("/api/notifications/read-all", req -> {
            notifications.markAllRead();
            return Response.okTrue();
        });
    }
}
