package microgrid.live;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Reads energy prices from data/prices.properties.
 *
 * Honest note: there is no free live API for Indian diesel prices, so these are
 * values typed into the file by hand. The file is read on every call, so an edit
 * shows up without restarting. If the file is missing or broken, safe built-in
 * values are used and the note says so.
 */
public final class PriceService {

    private static final Path DEFAULT_FILE = Path.of("data", "prices.properties");
    private static final Prices BUILT_IN = new Prices(90.5, 3.6, 8.5, "2026-11-25",
            "Built-in values (data/prices.properties could not be read)");

    private final Path file;

    public PriceService() {
        this(DEFAULT_FILE);
    }

    public PriceService(Path file) {
        this.file = file;
    }

    public Prices current() {
        Properties p = new Properties();
        try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            p.load(in);
            return new Prices(
                    positive(p, "dieselRsPerLitre"),
                    positive(p, "kwhPerLitre"),
                    positive(p, "gridTariffRsPerKwh"),
                    p.getProperty("asOf", BUILT_IN.asOf()),
                    p.getProperty("source", "Values entered by hand"));
        } catch (IOException | IllegalArgumentException e) {
            return BUILT_IN;
        }
    }

    private static double positive(Properties p, String key) {
        double value = Double.parseDouble(p.getProperty(key, "")); // NumberFormatException is an IllegalArgumentException
        if (value <= 0) throw new IllegalArgumentException(key + " must be positive");
        return value;
    }
}
