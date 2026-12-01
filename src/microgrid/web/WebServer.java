package microgrid.web;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.concurrent.Executors;

import com.sun.net.httpserver.HttpContext;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

/**
 * A small web server built only with Java's standard library.
 *  - "/"            : the dashboard files from the web/ folder (public)
 *  - "/api/..."     : JSON API handlers, each one behind the AuthFilter (sign-in required)
 * The server picks the handler with the LONGEST matching path prefix, so
 * "/api/ai/" goes to the AI module and every other "/api/..." to the Router.
 */
public class WebServer {

    private static final int WORKER_THREADS = 8;

    private final HttpServer server;
    private final AuthFilter guard;

    public WebServer(int port, Path webRoot, AuthFilter guard) throws IOException {
        this.server = HttpServer.create(new InetSocketAddress("localhost", port), 0);
        this.guard = guard;
        server.setExecutor(Executors.newFixedThreadPool(WORKER_THREADS));  // slow requests do not block others
        server.createContext("/", new StaticFileHandler(webRoot));
    }

    /** Adds an API handler under a path prefix, protected by the sign-in check. */
    public void mountApi(String pathPrefix, HttpHandler handler) {
        HttpContext context = server.createContext(pathPrefix, handler);
        context.getFilters().add(guard);
    }

    public void start() {
        server.start();
    }
}
