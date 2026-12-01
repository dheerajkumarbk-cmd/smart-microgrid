package microgrid.sim;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Diesel price and generator efficiency used to turn kWh into litres and rupees.
 * Read from data/prices.properties when it exists, otherwise sensible defaults.
 *
 * @param fromFile true if the values came from the file
 */
public record FuelPrices(double dieselRsPerLitre, double kwhPerLitre, boolean fromFile) {

    private static final double DEFAULT_RS_PER_LITRE = 90.5;
    private static final double DEFAULT_KWH_PER_LITRE = 3.6;

    /** Loads the prices; any missing or bad value falls back to its default. */
    public static FuelPrices load(Path file) {
        Properties p = new Properties();
        boolean found = false;
        if (Files.isReadable(file)) {
            try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                p.load(in);
                found = true;
            } catch (IOException | IllegalArgumentException ex) {
                found = false;                          // unreadable file: use the defaults
            }
        }
        return new FuelPrices(positive(p, "dieselRsPerLitre", DEFAULT_RS_PER_LITRE),
                positive(p, "kwhPerLitre", DEFAULT_KWH_PER_LITRE), found);
    }

    private static double positive(Properties p, String key, double fallback) {
        try {
            double v = Double.parseDouble(p.getProperty(key, "").trim());
            return v > 0 ? v : fallback;
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    public double dieselRsPerKwh() {
        return dieselRsPerLitre / kwhPerLitre;
    }
}
