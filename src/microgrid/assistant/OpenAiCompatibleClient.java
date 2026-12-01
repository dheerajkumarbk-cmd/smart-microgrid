package microgrid.assistant;

import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.ToIntFunction;
import java.util.regex.Pattern;

import microgrid.core.Json;
import microgrid.sim.JsonReader;

/**
 * A ChatModel for any server that speaks the OpenAI "chat completions" format
 * (POST {base}/chat/completions with {model, messages:[{role, content}]}).
 *
 * The same class talks to two very different providers (ADAPTER + configuration):
 *  - GROQ: a cloud service with very fast hardware, needs an API key (Bearer header);
 *  - OLLAMA: a local server on this PC (http://localhost:11434/v1), no key, works offline.
 *
 * If the configured model is retired, busy or too slow, it asks the server for its
 * model list (GET {base}/models), tries the other chat models (best first) and
 * remembers the one that answered.
 */
public final class OpenAiCompatibleClient implements ChatModel {

    private static final Pattern SAFE_MODEL = Pattern.compile("[A-Za-z0-9._:/-]+");
    private static final String TIMEOUT_MESSAGE_SUFFIX = " took too long to answer. Please try again.";
    private static final int MAX_FALLBACKS = 3;

    /** "provider|configured model" -> the model that really works. */
    private static final Map<String, String> RESOLVED = new ConcurrentHashMap<>();

    private final String provider;          // shown to the user, e.g. "Groq"
    private final String baseUrl;           // e.g. https://api.groq.com/openai/v1
    private final String apiKey;            // null or empty for a local server
    private final String model;
    private final String configHint;        // where the user can fix settings
    private final Duration timeout;
    private final ToIntFunction<String> rank;   // lower = better fallback model
    private final HttpClient http;

    public OpenAiCompatibleClient(String provider, String baseUrl, String apiKey, String model,
                                  String configHint, Duration timeout, ToIntFunction<String> rank) {
        this.provider = provider;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.apiKey = apiKey == null ? "" : apiKey;
        this.model = model;
        this.configHint = configHint;
        this.timeout = timeout;
        this.rank = rank;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    public String provider() { return provider; }

    @Override
    public String modelName() {
        return RESOLVED.getOrDefault(provider + "|" + model, model);
    }

    @Override
    public String reply(String systemInstruction, List<ChatTurn> conversation) throws ChatException {
        String first = modelName();
        HttpResponse<String> response = postOrTimeout(first, systemInstruction, conversation);
        if (response != null && response.statusCode() == 200) return replyText(response.body());
        if (!worthAnotherModel(response)) throw new ChatException(explain(response));

        List<String> tried = new ArrayList<>(List.of(first));
        for (String candidate : chatModels()) {
            if (tried.contains(candidate)) continue;
            if (tried.size() > MAX_FALLBACKS) break;
            tried.add(candidate);
            HttpResponse<String> next = postOrTimeout(candidate, systemInstruction, conversation);
            if (next != null && next.statusCode() == 200) {
                RESOLVED.put(provider + "|" + model, candidate);
                return replyText(next.body());
            }
            response = next;
            if (!worthAnotherModel(next)) break;
        }
        throw new ChatException(response == null ? provider + TIMEOUT_MESSAGE_SUFFIX : explain(response));
    }

    // ----- request -----

    private String requestBody(String model, String systemInstruction, List<ChatTurn> conversation) {
        List<String> messages = new ArrayList<>();
        messages.add("{\"role\":\"system\",\"content\":" + Json.str(systemInstruction) + "}");
        for (ChatTurn t : conversation) {
            String role = t.role() == ChatTurn.Role.USER ? "user" : "assistant";
            messages.add("{\"role\":" + Json.str(role) + ",\"content\":" + Json.str(t.text()) + "}");
        }
        return "{" + Json.field("model", model) + ",\"messages\":" + Json.array(messages)
                + ",\"temperature\":0.4,\"max_tokens\":600,\"stream\":false}";
    }

    private HttpResponse<String> postOrTimeout(String model, String system, List<ChatTurn> conversation)
            throws ChatException {
        if (!SAFE_MODEL.matcher(model).matches()) {
            throw new ChatException("The model name in " + configHint + " is not valid.");
        }
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(baseUrl + "/chat/completions"))
                .timeout(timeout)
                .header("Content-Type", "application/json; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody(model, system, conversation), StandardCharsets.UTF_8));
        if (!apiKey.isEmpty()) b.header("Authorization", "Bearer " + apiKey);   // never in the URL
        try {
            return send(b.build());
        } catch (TimedOut t) {
            return null;
        }
    }

    private static final class TimedOut extends Exception {
        private static final long serialVersionUID = 1L;
    }

    private HttpResponse<String> send(HttpRequest request) throws ChatException, TimedOut {
        try {
            return http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (HttpTimeoutException ex) {
            throw new TimedOut();
        } catch (ConnectException ex) {
            throw new ChatException(apiKey.isEmpty()
                    ? provider + " is not running on this PC. Start Ollama (it runs in the system tray)."
                    : "Could not reach " + provider + ". Check the internet connection.");
        } catch (IOException ex) {
            throw new ChatException("Could not reach " + provider + ". Check the internet connection.");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ChatException("The request to " + provider + " was interrupted.");
        }
    }

    private static boolean worthAnotherModel(HttpResponse<String> r) {
        if (r == null) return true;
        int s = r.statusCode();
        String body = r.body() == null ? "" : r.body();
        return s == 404 || s == 429 || s >= 500
                || (s == 400 && (body.contains("decommissioned") || body.contains("model_not_found")
                                 || body.contains("does not exist") || body.contains("not found")));
    }

    /** The server's chat-capable models, best first (according to the rank function). */
    private List<String> chatModels() {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(baseUrl + "/models")).timeout(Duration.ofSeconds(8)).GET();
            if (!apiKey.isEmpty()) b.header("Authorization", "Bearer " + apiKey);
            HttpResponse<String> r = send(b.build());
            if (r.statusCode() != 200) return List.of();
            List<String> names = new ArrayList<>();
            Object data = JsonReader.asObject((Map<?, ?>) JsonReader.parse(r.body())).get("data");
            if (data instanceof List<?> list) {
                for (Object item : list) {
                    if (item instanceof Map<?, ?> m && m.get("id") instanceof String id) {
                        boolean notChat = id.matches(".*(whisper|tts|guard|embed|playai|orpheus|prompt-guard|safeguard).*");
                        if (!notChat) names.add(id);
                    }
                }
            }
            names.sort(Comparator.comparingInt(rank).thenComparing(Comparator.naturalOrder()));
            return names;
        } catch (ChatException | TimedOut | RuntimeException ex) {
            return List.of();
        }
    }

    // ----- response -----

    private String replyText(String json) throws ChatException {
        try {
            Map<String, Object> root = JsonReader.asObject((Map<?, ?>) JsonReader.parse(json));
            if (root.get("choices") instanceof List<?> choices && !choices.isEmpty()
                    && choices.get(0) instanceof Map<?, ?> choice
                    && choice.get("message") instanceof Map<?, ?> msg
                    && msg.get("content") instanceof String text && !text.isBlank()) {
                return stripThinking(text).trim();
            }
            throw new ChatException(provider + " returned an empty answer.");
        } catch (ClassCastException | IllegalArgumentException ex) {
            throw new ChatException(provider + " sent an answer that could not be read.");
        }
    }

    /** Some reasoning models put their private notes in <think>...</think>; only the answer is shown. */
    private static String stripThinking(String text) {
        return text.replaceAll("(?s)<think>.*?</think>", "");
    }

    /** A friendly explanation of an error status. The provider's own text is not passed on. */
    private String explain(HttpResponse<String> r) {
        int s = r.statusCode();
        if (s == 401 || s == 403) return "The " + provider + " API key was rejected. Check " + configHint + ".";
        if (s == 429) return "The " + provider + " free limit is used up for now. Wait a minute and try again.";
        if (s == 404) return apiKey.isEmpty()
                ? "The local model is not downloaded yet. Run: ollama pull " + model
                : "The " + provider + " model was not found. Check " + configHint + ".";
        if (s >= 500) return provider + " is having problems right now. Please try again shortly.";
        return provider + " could not answer (HTTP " + s + ").";
    }
}
