package microgrid.assistant;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import microgrid.ai.MicrogridAi;
import microgrid.core.Json;
import microgrid.grid.Microgrid;
import microgrid.notify.Notifier;
import microgrid.sim.HttpJson;
import microgrid.sim.JsonReader;

/**
 * HTTP entry point of the ASSISTANT (mounted at /api/assistant/):
 *   GET  /api/assistant/status  -> {configured, model, providers[]}
 *   POST /api/assistant/chat    -> {reply, model, grounded}
 *
 * For every question it builds a grounded system instruction (live grid facts +
 * AI forecast + glossary) and asks the ProviderChain (Groq, then Gemini, then a local
 * Ollama model). The API keys stay on the server.
 */
public class AssistantApiHandler implements HttpHandler {

    private static final int MAX_BODY_BYTES = 64 * 1024;
    private static final int MAX_MESSAGE_CHARS = 2000;
    private static final int MAX_HISTORY_TURNS = 10;
    private static final String NOT_CONFIGURED = "No AI provider is set up. Add a Groq key to config/groq.properties "
            + "(or a Gemini key, or install Ollama for the local model).";

    private final Microgrid grid;
    private MicrogridAi ai;            // created on first use; see aiModule()
    private boolean aiUnavailable;

    /**
     * @param notifier accepted so every handler is built the same way; the assistant
     *                 raises no alerts of its own
     */
    public AssistantApiHandler(Microgrid grid, Notifier notifier) {
        this.grid = grid;
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        if (path.endsWith("/")) path = path.substring(0, path.length() - 1);
        String action = path.substring(path.lastIndexOf('/') + 1);
        String method = ex.getRequestMethod().toUpperCase(Locale.ROOT);
        try {
            switch (action) {
                case "status" -> {
                    if (allow(ex, method, "GET")) status(ex);
                }
                case "chat" -> {
                    if (allow(ex, method, "POST")) chat(ex);
                }
                default -> HttpJson.send(ex, 404, Json.error("Unknown assistant endpoint: " + action));
            }
        } catch (IllegalArgumentException bad) {
            HttpJson.send(ex, 400, Json.error(bad.getMessage()));
        }
    }

    private static boolean allow(HttpExchange ex, String method, String expected) throws IOException {
        if (method.equals(expected)) return true;
        ex.getResponseHeaders().set("Allow", expected);
        HttpJson.send(ex, 405, Json.error("Use " + expected + " for this endpoint."));
        return false;
    }

    /** {configured, model, providers:[{id, label, ready, model?, problem?}]} */
    private static void status(HttpExchange ex) throws IOException {
        ProviderChain chain = ProviderChain.load();
        List<String> items = new ArrayList<>();
        for (ProviderChain.Provider p : chain.providers()) {
            items.add("{" + Json.field("id", p.id()) + "," + Json.field("label", p.label()) + ","
                    + Json.field("ready", p.ready()) + ","
                    + (p.ready() ? Json.field("model", p.model().modelName()) : Json.field("problem", p.problem())) + "}");
        }
        HttpJson.send(ex, 200, "{" + Json.field("configured", chain.anyReady()) + ","
                + Json.field("model", chain.modelName()) + ",\"providers\":" + Json.array(items) + "}");
    }

    private void chat(HttpExchange ex) throws IOException {
        Map<String, Object> body = JsonReader.parseObject(HttpJson.readBody(ex, MAX_BODY_BYTES));
        List<ChatTurn> conversation = history(body.get("history"));
        conversation.add(new ChatTurn(ChatTurn.Role.USER, message(body.get("message"))));

        ProviderChain model = ProviderChain.load();      // config files read every time: no restart needed
        if (!model.anyReady()) {
            HttpJson.send(ex, 200, "{\"reply\":null," + Json.field("error", NOT_CONFIGURED) + "}");
            return;
        }
        try {
            String reply = model.reply(new GroundingBuilder(grid, aiModule()).build(), conversation);
            HttpJson.send(ex, 200, "{" + Json.field("reply", reply) + "," + Json.field("model", model.modelName())
                    + "," + Json.field("grounded", true) + "}");
        } catch (ChatException failed) {
            HttpJson.send(ex, 200, "{\"reply\":null," + Json.field("error", failed.getMessage()) + ","
                    + Json.field("model", model.modelName()) + "}");
        }
    }

    private static String message(Object value) {
        if (!(value instanceof String text) || text.isBlank()) {
            throw new IllegalArgumentException("Please type a question (\"message\" is missing).");
        }
        if (text.length() > MAX_MESSAGE_CHARS) {
            throw new IllegalArgumentException("The question is too long (limit " + MAX_MESSAGE_CHARS + " characters).");
        }
        return text.trim();
    }

    /** The last 10 turns of the earlier conversation; unknown or empty entries are skipped. */
    private static List<ChatTurn> history(Object value) {
        List<ChatTurn> turns = new ArrayList<>();
        if (!(value instanceof List<?> items)) return turns;
        for (Object item : items.subList(Math.max(0, items.size() - MAX_HISTORY_TURNS), items.size())) {
            if (!(item instanceof Map<?, ?> m) || !(m.get("text") instanceof String text) || text.isBlank()) continue;
            ChatTurn.Role role = "user".equals(m.get("role")) ? ChatTurn.Role.USER : ChatTurn.Role.MODEL;
            String clipped = text.length() > MAX_MESSAGE_CHARS ? text.substring(0, MAX_MESSAGE_CHARS) : text;
            turns.add(new ChatTurn(role, clipped));
        }
        return turns;
    }

    /**
     * ONE AI module for the assistant, created on first use. It gets a do-nothing
     * Notifier: the main AI module already raises the alerts, so this copy must not
     * raise them twice. If it cannot be created, answers are grounded without the forecast.
     */
    private synchronized MicrogridAi aiModule() {
        if (ai == null && !aiUnavailable) {
            try {
                ai = new MicrogridAi(grid, (level, title, message, hour) -> { });
            } catch (RuntimeException ex) {
                aiUnavailable = true;
            }
        }
        return ai;
    }
}
