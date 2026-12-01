package microgrid.live;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

import com.sun.net.httpserver.HttpExchange;

import microgrid.core.Json;

/** Small helper that sends a JSON answer to the browser. Used by the live and AI handlers. */
public final class JsonReply {

    private JsonReply() { } // only static methods

    public static void send(HttpExchange ex, int status, String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.sendResponseHeaders(status, body.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(body);
        }
    }

    /** Sends {"error": "..."} with the given HTTP status. */
    public static void error(HttpExchange ex, int status, String message) throws IOException {
        send(ex, status, "{" + Json.field("error", oneLine(message)) + "}");
    }

    /** 405 answer that also tells the browser which method is allowed. */
    public static void methodNotAllowed(HttpExchange ex, String allowed) throws IOException {
        ex.getResponseHeaders().set("Allow", allowed);
        error(ex, 405, "Use " + allowed + " for " + ex.getRequestURI().getPath());
    }

    /** Removes line breaks so a message is safe inside a JSON string. */
    public static String oneLine(String text) {
        return text == null ? "" : text.replaceAll("[\\r\\n\\t]+", " ");
    }
}
