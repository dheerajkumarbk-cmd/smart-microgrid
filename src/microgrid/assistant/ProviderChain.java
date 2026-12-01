package microgrid.assistant;

import java.io.IOException;
import java.io.Reader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

/**
 * CHAIN OF RESPONSIBILITY over several language models: the question goes to the first
 * provider; if it fails (no key, busy, offline, too slow) the next one gets it.
 *
 * Default order (config/assistant.properties, PROVIDER_ORDER):
 *   1. groq   - cloud, very fast, free key  (config/groq.properties)
 *   2. gemini - cloud, Google               (config/gemini.properties)
 *   3. local  - Ollama on this PC, works with no internet (config/local.properties)
 *
 * All settings files are read again on every request, so a pasted key works without a restart.
 * The chain itself is a ChatModel, so the HTTP handler does not know how many providers exist.
 */
public final class ProviderChain implements ChatModel {

    private static final Path CONFIG = Path.of("config");
    private static final String DEFAULT_ORDER = "groq,gemini,local";

    /** One provider that is set up, or the reason it is not. */
    public record Provider(String id, String label, ChatModel model, String problem) {
        public boolean ready() { return model != null; }
    }

    private final List<Provider> providers;
    private String answeredBy;

    private ProviderChain(List<Provider> providers) {
        this.providers = providers;
    }

    /** Reads the config files and builds the chain in the configured order. */
    public static ProviderChain load() {
        Properties order = read(CONFIG.resolve("assistant.properties"));
        List<Provider> list = new ArrayList<>();
        for (String id : order.getProperty("PROVIDER_ORDER", DEFAULT_ORDER).toLowerCase(Locale.ROOT).split("[,\\s]+")) {
            switch (id) {
                case "groq" -> list.add(groq());
                case "gemini" -> list.add(gemini());
                case "local", "ollama" -> list.add(local());
                default -> { }                          // unknown names are ignored
            }
        }
        return new ProviderChain(list);
    }

    public List<Provider> providers() { return List.copyOf(providers); }

    public boolean anyReady() { return providers.stream().anyMatch(Provider::ready); }

    @Override
    public String modelName() {
        if (answeredBy != null) return answeredBy;
        return providers.stream().filter(Provider::ready).findFirst()
                .map(p -> p.label() + " · " + p.model().modelName()).orElse("none");
    }

    @Override
    public String reply(String systemInstruction, List<ChatTurn> conversation) throws ChatException {
        List<String> problems = new ArrayList<>();
        for (Provider p : providers) {
            if (!p.ready()) { problems.add(p.label() + ": " + p.problem()); continue; }
            try {
                String text = p.model().reply(systemInstruction, conversation);
                answeredBy = p.label() + " · " + p.model().modelName();
                return text;
            } catch (ChatException failed) {
                problems.add(p.label() + ": " + failed.getMessage());
            }
        }
        throw new ChatException(problems.isEmpty()
                ? "No AI provider is set up. Add a key to config/groq.properties."
                : "No AI provider could answer. " + String.join(" | ", problems));
    }

    // ----- the providers -----

    private static Provider groq() {
        Properties p = read(CONFIG.resolve("groq.properties"));
        String key = p.getProperty("GROQ_API_KEY", "").trim();
        if (key.isEmpty()) return new Provider("groq", "Groq", null, "no key in config/groq.properties");
        String model = p.getProperty("GROQ_MODEL", "").trim();
        return new Provider("groq", "Groq", new OpenAiCompatibleClient("Groq", "https://api.groq.com/openai/v1", key,
                model.isEmpty() ? "openai/gpt-oss-120b" : model, "config/groq.properties",
                Duration.ofSeconds(20), ProviderChain::groqRank), null);
    }

    /** Big general models first, then smaller fast ones, previews last. */
    private static int groqRank(String id) {
        String n = id.toLowerCase(Locale.ROOT);
        int r = n.contains("versatile") || n.contains("70b") || n.contains("120b") || n.contains("maverick") ? 0
              : n.contains("scout") || n.contains("32b") || n.contains("qwen") || n.contains("kimi") ? 1
              : n.contains("instant") || n.contains("8b") || n.contains("20b") ? 2 : 3;
        return r + (n.contains("preview") ? 5 : 0);
    }

    private static Provider gemini() {
        GeminiConfig c = GeminiConfig.load(CONFIG.resolve("gemini.properties"));
        if (!c.isConfigured()) return new Provider("gemini", "Gemini", null, "no key in config/gemini.properties");
        return new Provider("gemini", "Gemini", new GeminiClient(c), null);
    }

    private static Provider local() {
        Properties p = read(CONFIG.resolve("local.properties"));
        if (!"true".equalsIgnoreCase(p.getProperty("LOCAL_ENABLED", "true").trim())) {
            return new Provider("local", "Local", null, "switched off in config/local.properties");
        }
        String url = p.getProperty("LOCAL_URL", "http://localhost:11434/v1").trim();
        String model = p.getProperty("LOCAL_MODEL", "llama3.2:3b").trim();
        String models = localModels(url);
        if (models == null) return new Provider("local", "Local", null, "Ollama is not running (install it from ollama.com)");
        if (!models.contains("\"" + model + "\"")) {
            return new Provider("local", "Local", null, "model not downloaded yet: run  ollama pull " + model);
        }
        // A small model on this laptop's GPU answers in a few seconds; the first answer also loads the model.
        return new Provider("local", "Local", new OpenAiCompatibleClient("Local model (Ollama)", url, "", model,
                "config/local.properties", Duration.ofSeconds(90), id -> id.equals(model) ? 0 : 1), null);
    }

    private static final HttpClient PING = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(800)).build();

    /** The local server's model list (raw JSON), or null if nothing answers on that address. */
    private static String localModels(String url) {
        try {
            HttpResponse<String> r = PING.send(HttpRequest.newBuilder(URI.create(url + "/models"))
                    .timeout(Duration.ofMillis(1500)).GET().build(), HttpResponse.BodyHandlers.ofString());
            return r.statusCode() == 200 ? r.body() : null;
        } catch (IOException | IllegalArgumentException ex) {
            return null;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    private static Properties read(Path file) {
        Properties p = new Properties();
        if (Files.isReadable(file)) {
            try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                p.load(in);
            } catch (IOException | IllegalArgumentException ex) {
                p.clear();
            }
        }
        return p;
    }
}
