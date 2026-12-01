package microgrid.sim;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

import com.sun.net.httpserver.HttpExchange;

/**
 * Small helpers for JSON over HTTP, shared by the simulation lab and the assistant:
 * read a request body (with a size limit) and send a JSON reply.
 */
public final class HttpJson {

    private HttpJson() { }   // utility class

    /** Reads the request body as UTF-8 text. Bodies over maxBytes are refused. */
    public static String readBody(HttpExchange ex, int maxBytes) throws IOException {
        try (InputStream in = ex.getRequestBody()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) > 0) {
                out.write(buffer, 0, n);
                if (out.size() > maxBytes) {
                    throw new IllegalArgumentException("The request body is too large (limit " + maxBytes + " bytes).");
                }
            }
            return out.toString(StandardCharsets.UTF_8);
        }
    }

    /** Sends a JSON text with the given HTTP status code. */
    public static void send(HttpExchange ex, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }
}
