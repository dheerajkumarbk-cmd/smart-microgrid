package microgrid.web;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

/**
 * Serves the dashboard files (HTML, CSS, JS, fonts ...) from the web/ folder.
 * SECURITY: a path like "/../config/gemini.properties" is resolved and then checked
 * to still be INSIDE web/, so no file outside that folder can ever be read.
 */
public class StaticFileHandler implements HttpHandler {

    private final Path webRoot;

    public StaticFileHandler(Path webRoot) {
        this.webRoot = webRoot.toAbsolutePath().normalize();
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        String method = ex.getRequestMethod();
        if (!method.equals("GET") && !method.equals("HEAD")) {
            sendText(ex, 405, "Method not allowed");
            return;
        }
        String path = ex.getRequestURI().getPath();
        if (path.equals("/")) path = "/index.html";

        Path file;
        try {
            file = webRoot.resolve(path.substring(1)).normalize();
        } catch (InvalidPathException e) {           // characters that are not allowed in file names
            sendText(ex, 404, "Not found");
            return;
        }
        if (!file.startsWith(webRoot) || !Files.isRegularFile(file)) {   // blocks "../" tricks
            sendText(ex, 404, "Not found");
            return;
        }
        HttpIo.sendBytes(ex, 200, contentType(file.getFileName().toString()), Files.readAllBytes(file));
    }

    private static String contentType(String name) {
        if (name.endsWith(".html"))  return "text/html; charset=utf-8";
        if (name.endsWith(".css"))   return "text/css; charset=utf-8";
        if (name.endsWith(".js"))    return "application/javascript; charset=utf-8";
        if (name.endsWith(".json"))  return "application/json; charset=utf-8";
        if (name.endsWith(".svg"))   return "image/svg+xml";
        if (name.endsWith(".woff2")) return "font/woff2";
        return "application/octet-stream";
    }

    private static void sendText(HttpExchange ex, int status, String text) throws IOException {
        HttpIo.sendBytes(ex, status, "text/plain; charset=utf-8", text.getBytes(StandardCharsets.UTF_8));
    }
}
