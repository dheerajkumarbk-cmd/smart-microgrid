package microgrid.ai;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import microgrid.core.Json;
import microgrid.grid.Microgrid;
import microgrid.live.JsonReply;
import microgrid.notify.Notifier;

/**
 * Web handler for /api/ai/...
 *
 *   GET /api/ai/forecast   12-hour forecast of demand, solar, wind, battery and shortage
 *   GET /api/ai/advice     plain-English advice built from that forecast
 */
public class AiApiHandler implements HttpHandler {

    private final MicrogridAi ai;

    public AiApiHandler(Microgrid grid, Notifier notifier) {
        this.ai = new MicrogridAi(grid, notifier);
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath().replaceAll("/+$", "");
        boolean known = path.equals("/api/ai/forecast") || path.equals("/api/ai/advice");
        if (!known) {
            JsonReply.error(ex, 404, "Unknown AI address: " + path);
            return;
        }
        if (!ex.getRequestMethod().equals("GET")) {
            JsonReply.methodNotAllowed(ex, "GET");
            return;
        }
        try {
            JsonReply.send(ex, 200, path.endsWith("forecast") ? ai.forecast().toJson() : adviceJson());
        } catch (RuntimeException e) {
            JsonReply.error(ex, 500, "AI error: " + e.getMessage());
        }
    }

    private String adviceJson() {
        List<String> items = new ArrayList<>();
        for (Advice a : ai.advice()) items.add(a.toJson());
        return "{\"items\":" + Json.array(items) + "}";
    }
}
