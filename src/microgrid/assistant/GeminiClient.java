package microgrid.assistant;

import java.io.IOException;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import microgrid.core.Json;
import microgrid.sim.JsonReader;

/**
 * Talks to Google's Gemini API (generateContent) with Java's built-in HttpClient.
 *
 * - The key goes ONLY in the "x-goog-api-key" header, never in the URL, a log or a reply.
 * - If the configured model is gone (404), overloaded (5xx) or out of quota (429), it asks Google for the
 *   list of models and tries the other "flash" text models (stable, newest first), remembers
 *   the one that answers and uses it next time.
 * - Every failure becomes a ChatException with a friendly message.
 */
public final class GeminiClient implements ChatModel {

    private static final String API = "https://generativelanguage.googleapis.com/v1beta/models";
    private static final Duration TIMEOUT = Duration.ofSeconds(15);
    private static final Pattern SAFE_MODEL = Pattern.compile("[A-Za-z0-9._-]+");
    private static final Pattern VERSION = Pattern.compile("gemini-(\\d+(?:\\.\\d+)?)");
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    /** Configured model name -> the model that really works (filled after a 404 fallback). */
    private static final Map<String, String> RESOLVED = new ConcurrentHashMap<>();

    private final GeminiConfig config;

    public GeminiClient(GeminiConfig config) {
        if (!config.isConfigured()) throw new IllegalArgumentException("Gemini API key is not set");
        this.config = config;
    }

    @Override
    public String modelName() {
        return RESOLVED.getOrDefault(config.model(), config.model());
    }

    @Override
    public String reply(String systemInstruction, List<ChatTurn> conversation) throws ChatException {
        String body = requestBody(systemInstruction, conversation);
        String first = modelName();
        HttpResponse<String> response = postOrTimeout(first, body);
        if (response != null && response.statusCode() == 200) return replyText(response.body());
        if (!worthAnotherModel(response)) throw new ChatException(explain(response));

        // The model is gone (404), overloaded (503/5xx), out of quota (429) or too slow:
        // try the other flash models this key can use, best first, and remember the one that works.
        List<String> tried = new ArrayList<>(List.of(first));
        for (String candidate : flashModels()) {
            if (tried.contains(candidate)) continue;
            if (tried.size() > MAX_FALLBACKS) break;
            tried.add(candidate);
            HttpResponse<String> next = postOrTimeout(candidate, body);
            if (next != null && next.statusCode() == 200) {
                RESOLVED.put(config.model(), candidate);
                return replyText(next.body());
            }
            response = next;
            if (!worthAnotherModel(next)) break;
        }
        throw new ChatException(response == null ? TIMEOUT_MESSAGE : explain(response));
    }

    private static final int MAX_FALLBACKS = 3;
    private static final String TIMEOUT_MESSAGE = "Gemini took too long to answer. Please try again.";

    /** Like post(), but a timeout returns null (so another model can be tried). */
    private HttpResponse<String> postOrTimeout(String model, String body) throws ChatException {
        try {
            return post(model, body);
        } catch (ChatException ex) {
            if (TIMEOUT_MESSAGE.equals(ex.getMessage())) return null;
            throw ex;
        }
    }

    private static boolean worthAnotherModel(HttpResponse<String> r) {
        if (r == null) return true;                       // timed out
        int status = r.statusCode();
        return status == 404 || status == 429 || status >= 500;
    }

    // ----- request -----

    /** Builds the JSON body: system instruction, the conversation and the generation settings. */
    private static String requestBody(String systemInstruction, List<ChatTurn> conversation) {
        List<String> contents = new ArrayList<>();
        for (ChatTurn turn : alternate(conversation)) {
            String role = turn.role() == ChatTurn.Role.USER ? "user" : "model";
            contents.add("{\"role\":" + Json.str(role) + ",\"parts\":[{\"text\":" + Json.str(turn.text()) + "}]}");
        }
        return "{"
                + "\"systemInstruction\":{\"parts\":[{\"text\":" + Json.str(systemInstruction) + "}]},"
                + "\"contents\":" + Json.array(contents) + ","
                + "\"generationConfig\":{\"temperature\":0.4,\"maxOutputTokens\":600}"
                + "}";
    }

    /**
     * Gemini wants the conversation to start with the user and to alternate
     * user / model. Leading model turns are dropped and back-to-back turns of the
     * same role are joined.
     */
    private static List<ChatTurn> alternate(List<ChatTurn> turns) {
        List<ChatTurn> out = new ArrayList<>();
        for (ChatTurn t : turns) {
            if (out.isEmpty() && t.role() == ChatTurn.Role.MODEL) continue;
            if (!out.isEmpty() && out.get(out.size() - 1).role() == t.role()) {
                ChatTurn last = out.remove(out.size() - 1);
                out.add(new ChatTurn(t.role(), last.text() + "\n" + t.text()));
            } else {
                out.add(t);
            }
        }
        return out;
    }

    private HttpResponse<String> post(String model, String body) throws ChatException {
        if (!SAFE_MODEL.matcher(model).matches()) {
            throw new ChatException("GEMINI_MODEL in config/gemini.properties is not a valid model name.");
        }
        HttpRequest request = HttpRequest.newBuilder(URI.create(API + "/" + model + ":generateContent"))
                .timeout(TIMEOUT)
                .header("Content-Type", "application/json; charset=utf-8")
                .header("x-goog-api-key", config.apiKey())
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        return send(request);
    }

    private HttpResponse<String> send(HttpRequest request) throws ChatException {
        try {
            return HTTP.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (HttpTimeoutException ex) {
            throw new ChatException(TIMEOUT_MESSAGE);
        } catch (IOException ex) {
            throw new ChatException("Could not reach Gemini. Check the internet connection.");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ChatException("The request to Gemini was interrupted.");
        }
    }

    // ----- model fallback -----

    /** Asks Google which models exist; returns the text "flash" models, best first. */
    private List<String> flashModels() throws ChatException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(API + "?pageSize=1000"))
                .timeout(TIMEOUT)
                .header("x-goog-api-key", config.apiKey())
                .GET()
                .build();
        HttpResponse<String> response = send(request);
        if (response.statusCode() != 200) throw new ChatException(explain(response));

        List<String> candidates = new ArrayList<>();
        for (Object item : listOf(objectOf(JsonReader.parse(response.body())).get("models"))) {
            Map<String, Object> m = objectOf(item);
            String name = String.valueOf(m.get("name")).replaceFirst("^models/", "");
            boolean canGenerate = listOf(m.get("supportedGenerationMethods")).contains("generateContent");
            boolean special = name.matches(".*(tts|image|audio|live|embed|thinking).*");
            if (canGenerate && name.contains("flash") && !special) candidates.add(name);
        }
        // Newest version first; at the same version prefer stable over preview, and full over "lite".
        // Stable before preview, full before "lite", then newest version first.
        return candidates.stream().sorted(Comparator
                .<String, Boolean>comparing(n -> n.contains("preview") || n.contains("exp"))
                .thenComparing(n -> n.contains("lite"))
                .thenComparing(Comparator.comparingDouble(GeminiClient::version).reversed())
                .thenComparing(Comparator.naturalOrder())).toList();
    }

    private static double version(String name) {
        Matcher m = VERSION.matcher(name);
        return m.find() ? Double.parseDouble(m.group(1)) : 0;
    }

    // ----- response -----

    /** Joins the text parts of the first candidate answer. */
    private static String replyText(String json) throws ChatException {
        try {
            Map<String, Object> root = objectOf(JsonReader.parse(json));
            List<Object> candidates = listOf(root.get("candidates"));
            if (candidates.isEmpty()) {
                Object reason = objectOf(root.get("promptFeedback")).get("blockReason");
                throw new ChatException("Gemini did not answer" + (reason == null ? "." : " (blocked: " + reason + ")."));
            }
            Map<String, Object> first = objectOf(candidates.get(0));
            StringBuilder text = new StringBuilder();
            for (Object part : listOf(objectOf(first.get("content")).get("parts"))) {
                Object t = objectOf(part).get("text");
                if (t instanceof String s) text.append(s);
            }
            if (text.isEmpty()) {
                throw new ChatException("Gemini returned an empty answer (reason: " + first.get("finishReason") + ").");
            }
            return text.toString().trim();
        } catch (IllegalArgumentException ex) {
            throw new ChatException("Gemini sent an answer that could not be read.");
        }
    }

    /** A friendly explanation of an error status. Google's own text is not passed on. */
    private static String explain(HttpResponse<String> response) {
        String body = response.body() == null ? "" : response.body();
        int status = response.statusCode();
        if (body.contains("API_KEY_INVALID") || body.contains("API key not valid") || status == 401) {
            return "The Gemini API key was rejected. Check GEMINI_API_KEY in config/gemini.properties.";
        }
        if (status == 403) return "This Gemini API key is not allowed to use the model. Check the key's project settings.";
        if (status == 429) return "The Gemini free quota is used up for now. Wait a minute and try again.";
        if (status == 404) return "The Gemini model was not found. Check GEMINI_MODEL in config/gemini.properties.";
        if (status >= 500) return "Gemini is having problems right now. Please try again shortly.";
        return "Gemini could not answer (HTTP " + status + ").";
    }

    private static Map<String, Object> objectOf(Object o) {
        return o instanceof Map<?, ?> m ? JsonReader.asObject(m) : Map.of();
    }

    private static List<Object> listOf(Object o) {
        if (!(o instanceof List<?> list)) return List.of();
        return new ArrayList<>(list);
    }
}
