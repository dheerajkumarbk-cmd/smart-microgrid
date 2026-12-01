package microgrid.web;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import microgrid.core.NotFoundException;

/**
 * A small ROUTER: maps "METHOD + path pattern" to a handler function.
 *
 *   router.get("/api/buildings/{id}", req -> ...);
 *
 * Parts written as {name} match any text and can be read with req.pathInt("name").
 * It is also the ONE place that turns exceptions into HTTP error responses:
 *   HttpError -> its own status, NotFoundException -> 404,
 *   IllegalArgumentException -> 400 (bad input), anything else -> 500.
 */
public class Router implements HttpHandler {

    /** A handler function: gets the request, returns the response (a FUNCTIONAL INTERFACE). */
    @FunctionalInterface
    public interface Handler {
        Response handle(Request request);
    }

    private record Route(String method, String[] parts, Handler handler) {

        /** The path parameters if the path fits this route's pattern, otherwise null. */
        Map<String, String> match(String[] pathParts) {
            if (pathParts.length != parts.length) return null;
            Map<String, String> params = new HashMap<>();
            for (int i = 0; i < parts.length; i++) {
                String p = parts[i];
                if (p.startsWith("{") && p.endsWith("}")) params.put(p.substring(1, p.length() - 1), pathParts[i]);
                else if (!p.equals(pathParts[i])) return null;
            }
            return params;
        }
    }

    private final List<Route> routes = new ArrayList<>();

    public Router get(String pattern, Handler handler)    { return add("GET", pattern, handler); }
    public Router post(String pattern, Handler handler)   { return add("POST", pattern, handler); }
    public Router put(String pattern, Handler handler)    { return add("PUT", pattern, handler); }
    public Router delete(String pattern, Handler handler) { return add("DELETE", pattern, handler); }

    private Router add(String method, String pattern, Handler handler) {
        routes.add(new Route(method, split(pattern), handler));
        return this;
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        Response response;
        try {
            response = route(ex);
        } catch (HttpError e) {
            response = Response.error(e.getStatus(), e.getMessage());
        } catch (NotFoundException e) {
            response = Response.error(404, e.getMessage());
        } catch (IllegalArgumentException e) {
            response = Response.error(400, e.getMessage());
        } catch (RuntimeException e) {
            e.printStackTrace();   // shown in the console for the developer
            response = Response.error(500, "Something went wrong on the server: " + e.getMessage());
        }
        for (Response.Header h : response.headers()) ex.getResponseHeaders().add(h.name(), h.value());
        HttpIo.sendJson(ex, response.status(), response.json());
    }

    private Response route(HttpExchange ex) {
        String method = ex.getRequestMethod();
        String[] pathParts = split(ex.getRequestURI().getPath());
        TreeSet<String> allowed = new TreeSet<>();   // methods that exist for this path
        for (Route r : routes) {
            Map<String, String> params = r.match(pathParts);
            if (params == null) continue;
            if (r.method().equals(method)) return r.handler().handle(new Request(ex, params));
            allowed.add(r.method());
        }
        if (allowed.isEmpty()) throw new HttpError(404, "Unknown API endpoint: " + ex.getRequestURI().getPath());
        ex.getResponseHeaders().set("Allow", String.join(", ", allowed));
        throw new HttpError(405, "Method " + method + " is not allowed here. Use " + String.join(" or ", allowed) + ".");
    }

    private static String[] split(String path) {
        String trimmed = path.replaceAll("^/+|/+$", "");
        return trimmed.isEmpty() ? new String[0] : trimmed.split("/");
    }
}
