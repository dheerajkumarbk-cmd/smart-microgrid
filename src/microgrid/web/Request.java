package microgrid.web;

import java.io.IOException;
import java.util.Map;

import com.sun.net.httpserver.HttpExchange;

import microgrid.auth.User;
import microgrid.core.JsonFields;

/**
 * One incoming API request, with easy access to its parts:
 * path parameters ({id} in /api/buildings/{id}), query parameters (?after=5),
 * the JSON body, cookies and the signed-in user.
 */
public final class Request {

    private final HttpExchange exchange;
    private final Map<String, String> pathParams;
    private final Map<String, String> query;

    Request(HttpExchange exchange, Map<String, String> pathParams) {
        this.exchange = exchange;
        this.pathParams = pathParams;
        this.query = HttpIo.parseQuery(exchange.getRequestURI().getRawQuery());
    }

    /** A path parameter that must be a whole number, e.g. the {id} of a building. */
    public int pathInt(String name) {
        String raw = pathParams.get(name);
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            throw new HttpError(404, "'" + raw + "' is not a valid " + name + ".");
        }
    }

    /** A query parameter, or null when it is not given. */
    public String query(String name) {
        String v = query.get(name);
        return v == null || v.isBlank() ? null : v;
    }

    public String requiredQuery(String name) {
        String v = query(name);
        if (v == null) throw new IllegalArgumentException("Missing parameter: " + name);
        return v;
    }

    /** A whole-number query parameter, or the default when it is not given. */
    public int queryInt(String name, int defaultValue) {
        String v = query(name);
        if (v == null) return defaultValue;
        try {
            return Integer.parseInt(v.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Parameter '" + name + "' must be a whole number.");
        }
    }

    /** The request body parsed as a JSON object (our own JsonParser). */
    public JsonFields jsonBody() {
        try {
            return JsonFields.parse(HttpIo.readBody(exchange), "");
        } catch (IOException e) {
            throw new HttpError(400, "Could not read the request body.");
        }
    }

    public String cookie(String name) {
        return HttpIo.cookie(exchange, name);
    }

    /** The signed-in user, put there by the AuthFilter. */
    public User user() {
        return (User) exchange.getAttribute(AuthFilter.USER_ATTRIBUTE);
    }
}
