package microgrid.web;

import java.util.ArrayList;
import java.util.List;

import microgrid.core.Json;

/** What an API handler answers: an HTTP status, a JSON body and optional extra headers. */
public final class Response {

    /** One extra HTTP header, e.g. Set-Cookie. */
    record Header(String name, String value) { }

    private final int status;
    private final String json;
    private final List<Header> headers = new ArrayList<>();

    private Response(int status, String json) {
        this.status = status;
        this.json = json;
    }

    /** 200 OK */
    public static Response ok(String json) { return new Response(200, json); }

    /** 201 Created: a new resource was made (e.g. a new building). */
    public static Response created(String json) { return new Response(201, json); }

    /** 200 with {"ok": true} */
    public static Response okTrue() { return ok("{\"ok\":true}"); }

    /** An error status with the standard body {"error": "..."}. */
    public static Response error(int status, String message) {
        return new Response(status, Json.error(message == null ? "Unknown error" : message));
    }

    public Response withHeader(String name, String value) {
        headers.add(new Header(name, value));
        return this;
    }

    int status()          { return status; }
    String json()         { return json; }
    List<Header> headers() { return headers; }
}
