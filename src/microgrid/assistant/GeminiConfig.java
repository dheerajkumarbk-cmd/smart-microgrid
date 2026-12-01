package microgrid.assistant;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * The Gemini settings from config/gemini.properties (GEMINI_API_KEY, GEMINI_MODEL).
 * The file is read again for every request, so a key pasted into it works without
 * restarting the server.
 *
 * SECRET HANDLING: the key is only ever put into the HTTP header sent to Google.
 * toString() is overridden so the key can never end up in a log or an error message.
 */
public record GeminiConfig(String apiKey, String model) {

    public static final String DEFAULT_MODEL = "gemini-3.8-flash";

    /** Reads the file. A missing or unreadable file simply means "not configured". */
    public static GeminiConfig load(Path file) {
        Properties p = new Properties();
        if (Files.isReadable(file)) {
            try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                p.load(in);
            } catch (IOException | IllegalArgumentException ex) {
                p.clear();                              // treat a broken file as empty
            }
        }
        String key = p.getProperty("GEMINI_API_KEY", "").trim();
        String model = p.getProperty("GEMINI_MODEL", "").trim();
        return new GeminiConfig(key, model.isEmpty() ? DEFAULT_MODEL : model);
    }

    public boolean isConfigured() {
        return !apiKey.isEmpty();
    }

    @Override
    public String toString() {
        return "GeminiConfig[model=" + model + ", apiKey=" + (isConfigured() ? "(hidden)" : "(not set)") + "]";
    }
}
