package microgrid.ai;

import microgrid.core.Json;
import microgrid.notify.Notifier;

/** One piece of advice for the operator (immutable). atHour = the hour it is about. */
public record Advice(Notifier.Level severity, String title, String detail, int atHour) {

    public String toJson() {
        return "{"
                + Json.field("severity", severity.name()) + ","
                + Json.field("title", title) + ","
                + Json.field("detail", detail) + ","
                + Json.field("atHour", atHour)
                + "}";
    }
}
