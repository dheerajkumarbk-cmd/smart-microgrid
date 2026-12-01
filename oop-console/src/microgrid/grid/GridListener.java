package microgrid.grid;

/**
 * OBSERVER PATTERN: anything that wants to hear about every finished hour.
 * The Microgrid keeps a list of listeners and calls them; it does not know
 * (or care) who they are. Example: AlertPrinter prints warnings.
 *
 * It has exactly one abstract method, so it is a FUNCTIONAL INTERFACE
 * and a lambda can be used as a listener too.
 */
@FunctionalInterface
public interface GridListener {
    void hourFinished(HourReport report);
}
